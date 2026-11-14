package com.ledgerai.personal

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.ColumnScope

// Resource-key overloads preserve the semantic English IDs expected by legacy field adapters.
@Composable fun Caption(text:Int)=Caption(UiCopy.original(text))
@Composable fun Field(label:Int,value:String,onChange:(String)->Unit,single:Boolean=true)=Field(UiCopy.original(label),value,onChange,single)
@Composable fun Choice(label:Int,value:String,options:List<String>,change:(String)->Unit)=Choice(UiCopy.original(label),value,options,change)
@Composable fun DateField(label:Int,value:String,change:(String)->Unit)=DateField(UiCopy.original(label),value,change)
@Composable fun Form(title:Int,dismiss:()->Unit,content:@Composable ColumnScope.()->Unit)=Form(UiCopy.original(title),dismiss,content=content)
@Composable fun SaveButton(text:Int,save:()->Unit)=SaveButton(UiCopy.original(text),save)
@Composable fun Toggle(title:Int,subtitle:String,value:Boolean,set:(Boolean)->Unit)=Toggle(UiCopy.original(title),subtitle,value,set)
@Composable fun PageTitle(title:Int,subtitle:String,action:(@Composable ()->Unit)?=null)=PageTitle(UiCopy.original(title),subtitle,action)
@Composable fun Section(title:Int,action:String?=null,onClick:()->Unit={})=Section(UiCopy.original(title),action,onClick)
@Composable fun Empty(title:Int,body:String)=Empty(UiCopy.original(title),body)
@Composable fun CircleAdd(label:Int,action:()->Unit)=CircleAdd(UiCopy.original(label),action)
@Composable fun GradientSummaryCard(title:Int,hidden:Boolean,toggle:()->Unit,tone:V6SummaryTone=V6SummaryTone.Neutral,content:@Composable ColumnScope.()->Unit)=GradientSummaryCard(UiCopy.original(title),hidden,toggle,tone,content)
