@file:Suppress("DEPRECATION")
package com.ledgerai.personal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.net.Uri
import android.view.TextureView
import android.view.Surface
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

/** Uses the platform camera API, with no network dependency or image upload. */
private class ReceiptCameraController(val context:Context,val failure:(String)->Unit):TextureView.SurfaceTextureListener {
    var camera:Camera?=null
    var texture:TextureView?=null
    private var portrait=true
    private fun fitPreview() {
        val view=texture?:return;val size=camera?.parameters?.previewSize?:return
        if(view.width==0 || view.height==0)return
        val ratio=if(portrait)size.height.toFloat()/size.width else size.width.toFloat()/size.height
        val frame=view.width.toFloat()/view.height
        val transform=android.graphics.Matrix()
        if(frame>ratio)transform.setScale(1f,frame/ratio,view.width/2f,view.height/2f)
        else transform.setScale(ratio/frame,1f,view.width/2f,view.height/2f)
        view.setTransform(transform)
    }
    fun start() {
        if(camera!=null || texture?.isAvailable!=true)return
        try {
            val info=Camera.CameraInfo();val id=(0 until Camera.getNumberOfCameras()).firstOrNull {Camera.getCameraInfo(it,info);info.facing==Camera.CameraInfo.CAMERA_FACING_BACK}?:0
            Camera.getCameraInfo(id,info)
            val opened=Camera.open(id);camera=opened
            val rotation=(context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
            val degrees=when(rotation){Surface.ROTATION_90->90;Surface.ROTATION_180->180;Surface.ROTATION_270->270;else->0}
            val orientation=(info.orientation-degrees+360)%360
            portrait=orientation==90 || orientation==270
            opened.setDisplayOrientation(orientation)
            val parameters=opened.parameters
            parameters.setRotation(orientation)
            if(parameters.supportedFocusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))parameters.focusMode=Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            val size=parameters.supportedPictureSizes.filter {it.width.toLong()*it.height<=12_000_000}.maxByOrNull {it.width.toLong()*it.height}
            size?.let {parameters.setPictureSize(it.width,it.height)}
            opened.parameters=parameters;opened.setPreviewTexture(texture!!.surfaceTexture);opened.startPreview();fitPreview()
        } catch(e:Exception){stop();failure("Camera unavailable. You can still choose a receipt from Gallery.")}
    }
    fun stop(){runCatching {camera?.stopPreview()};camera?.release();camera=null}
    fun flash(enabled:Boolean){runCatching {camera?.let {c->val p=c.parameters;val mode=if(enabled)Camera.Parameters.FLASH_MODE_TORCH else Camera.Parameters.FLASH_MODE_OFF;if(p.supportedFlashModes?.contains(mode)==true){p.flashMode=mode;c.parameters=p}}}}
    fun capture(done:(Uri)->Unit) {
        val active=camera?:return failure("Camera is not ready. Try Gallery or reopen Scan.")
        runCatching {active.takePicture(null,null){bytes,_->
            runCatching {val folder=File(context.cacheDir,"receipts").apply {mkdirs()};val file=File(folder,"capture-${uid()}.jpg");file.writeBytes(bytes);done(FileProvider.getUriForFile(context,"${context.packageName}.files",file))}.onFailure {failure("Couldn't save the photo. Please try again.");runCatching {active.startPreview()}}
        }}.onFailure {failure("Couldn't capture. Please try again.")}
    }
    override fun onSurfaceTextureAvailable(surface:SurfaceTexture,width:Int,height:Int){start()}
    override fun onSurfaceTextureSizeChanged(surface:SurfaceTexture,width:Int,height:Int){fitPreview()}
    override fun onSurfaceTextureDestroyed(surface:SurfaceTexture):Boolean {stop();return true}
    override fun onSurfaceTextureUpdated(surface:SurfaceTexture){}
}

@Composable fun ReceiptCamera(dismiss:()->Unit,captured:(Uri)->Unit) {
    val context=LocalContext.current;val owner=LocalLifecycleOwner.current
    var permitted by remember {mutableStateOf(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)}
    var error by remember {mutableStateOf("")};var taking by remember {mutableStateOf(false)}
    var preview by remember {mutableStateOf<Uri?>(null)};var handedOff by remember {mutableStateOf(false)}
    val controller=remember {ReceiptCameraController(context){error=it;taking=false}}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){permitted=it;if(!it)error="Camera permission is off. Use Gallery or allow camera access in Android Settings."}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){preview=uri;controller.stop()}}
    DisposableEffect(Unit){onDispose{if(!handedOff)preview?.let {TemporaryMedia.deleteCapture(context,it)}}}
    LaunchedEffect(Unit){if(!permitted)permission.launch(Manifest.permission.CAMERA)}
    DisposableEffect(owner,permitted){val observer=LifecycleEventObserver {_,event->if(event==Lifecycle.Event.ON_PAUSE)controller.stop() else if(event==Lifecycle.Event.ON_RESUME && permitted)controller.start()};owner.lifecycle.addObserver(observer);onDispose {owner.lifecycle.removeObserver(observer);controller.stop()}}
    var resumed by remember {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))}
    DisposableEffect(owner){val observer=LifecycleEventObserver {_,_->resumed=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)};owner.lifecycle.addObserver(observer);onDispose{owner.lifecycle.removeObserver(observer)}}
    var flash by remember {mutableStateOf(false)}
    val reduced=android.provider.Settings.Global.getFloat(context.contentResolver,android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f
    val scan=if(!reduced&&resumed){val transition=rememberInfiniteTransition(label="receipt scan");transition.animateFloat(.15f,.85f,infiniteRepeatable(tween(2200,easing=LinearEasing),RepeatMode.Reverse),label="scan line").value}else .5f
    preview?.let {uri->V6ReceiptPhotoReview(uri,{TemporaryMedia.deleteCapture(context,uri);preview=null;taking=false},{handedOff=true;captured(uri)});return}
    Dialog(onDismissRequest=dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        Box(Modifier.fillMaxSize().testTag("receipt-camera").background(Color.Black),contentAlignment=Alignment.Center) {
            if(permitted)AndroidView(factory={TextureView(it).also {view->controller.texture=view;view.surfaceTextureListener=controller}},modifier=Modifier.fillMaxSize()) else Text(UiCopy.key(R.string.ui_allow_camera_access_or_choose_gallery_c5802a72),color=Color.White)
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(bottom=28.dp).padding(horizontal=20.dp,vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){FilledIconButton(dismiss,shape=CircleShape,colors=IconButtonDefaults.filledIconButtonColors(containerColor=Color(0xCC171717),contentColor=Color.White)){Icon(ArqIcons.ArrowBack,UiCopy.key(R.string.ui_close_camera_6a8adc94))};FilledIconButton({flash=!flash;controller.flash(flash)},shape=CircleShape,colors=IconButtonDefaults.filledIconButtonColors(containerColor=Color(0xCC171717),contentColor=if(flash)Lavender else Color.White)){Icon(ArqIcons.Flashlight,UiCopy.key(if(flash)R.string.aiux_flashlight_off else R.string.aiux_flashlight_on))}}
                Spacer(Modifier.height(18.dp))
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal=6.dp).border(1.dp,Lavender.copy(alpha=.6f),RoundedCornerShape(28.dp))) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(scan),contentAlignment=Alignment.BottomCenter){Box(Modifier.fillMaxWidth().height(3.dp).background(Brush.verticalGradient(listOf(Color.Transparent,Lavender.copy(alpha=.4f)))))}
                }
                Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black))).padding(top=18.dp,bottom=12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(error.isNotEmpty())Text(UiCopy.text(error),color=Color.White)
                    Text(UiCopy.key(R.string.ui_scan_receipt_13ea7e52),color=Color.White)
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly) {
                        FilledIconButton({gallery.launch("image/*")},shape=CircleShape){Icon(ArqIcons.PhotoLibrary,UiCopy.key(R.string.ui_choose_image_346eea72))}
                        FilledIconButton(onClick={taking=true;controller.capture {uri->preview=uri;taking=false;controller.stop()}},enabled=permitted&&!taking,modifier=Modifier.size(72.dp).testTag("receipt-shutter"),shape=CircleShape){Icon(ArqIcons.CameraAlt,UiCopy.key(R.string.ui_capture_receipt_ae74ddd9))}
                        Spacer(Modifier.size(48.dp))
                    }
                }
            }
        }
    }
}
