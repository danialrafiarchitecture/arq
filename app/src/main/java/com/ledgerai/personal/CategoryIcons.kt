package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector

object CategoryIcons {
    val choices get()=linkedMapOf("Food" to ArqIcons.Restaurant,"Shopping" to ArqIcons.ShoppingBag,"Transport" to ArqIcons.DirectionsCar,"Home" to ArqIcons.Home,"Health" to ArqIcons.Health,"Personal" to ArqIcons.Person,"Pets" to ArqIcons.Paw,"Charity" to ArqIcons.Heart,"Family" to ArqIcons.Family,"Entertainment" to ArqIcons.PlayCircle,"Education" to ArqIcons.Book,"Fees" to ArqIcons.Receipt,"Salary" to ArqIcons.Work,"Business" to ArqIcons.Business,"Interest" to ArqIcons.TrendingUp,"Income" to ArqIcons.SouthWest,"Other" to ArqIcons.Category,"Savings" to ArqIcons.Savings,"Goal" to ArqIcons.TrackChanges,"Transfer" to ArqIcons.SwapHoriz)
    fun default(name:String)=when(Taxonomy.canonical(name)) {
        "Transfer"->"Transfer";"Savings","Savings withdrawal"->"Savings"
        "Food & Dining"->"Food";"Shopping"->"Shopping";"Transport"->"Transport";"Home & Utilities"->"Home";"Health"->"Health"
        "Personal"->"Personal";"Pets"->"Pets";"Charity"->"Charity";"Family","Personal & Family"->"Family";"Entertainment"->"Entertainment";"Education & Work"->"Education"
        "Fees & Taxes"->"Fees";"Salary"->"Salary";"Business & Freelance"->"Business";"Interest & Rewards"->"Interest";"Other Income"->"Income";else->"Other"
    }
    var records by mutableStateOf<List<Category>>(emptyList())
    fun key(name:String)=records.firstOrNull {!it.archived && it.name==Taxonomy.canonical(name)}?.icon?.takeIf {it in choices}?:default(name)
    fun vector(name:String):ImageVector=choices[key(name)]?:ArqIcons.Category
}
