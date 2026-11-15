package com.ledgerai.personal

import android.content.Context
import android.graphics.*

/** Tiny passive widget decoration; the original vector logo is still rendered separately. */
internal object WidgetBadgeArtwork {
    fun draw(context:Context,sizeDp:Float):Bitmap {
        val density=context.resources.displayMetrics.density
        val pixels=(sizeDp*density).toInt().coerceIn(16,512)
        val bitmap=Bitmap.createBitmap(pixels,pixels,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap);val center=pixels/2f;val radius=center-1f
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader=RadialGradient(center,center,radius,intArrayOf(0x77D0A329,0x44D0A329,0x00D0A329),floatArrayOf(0f,.65f,1f),Shader.TileMode.CLAMP)
        canvas.drawCircle(center,center,radius,paint)
        paint.shader=null;paint.color=0xFF17180F.toInt()
        val ring=(radius-4f*density).coerceAtLeast(1f)
        canvas.drawCircle(center,center,ring,paint)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=density;paint.color=0xFFC3A847.toInt()
        canvas.drawCircle(center,center,ring,paint)
        return bitmap
    }
}
