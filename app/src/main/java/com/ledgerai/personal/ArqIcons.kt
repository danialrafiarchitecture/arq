package com.ledgerai.personal

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Original vectors: soft silhouettes, open counters and round-ended detail strokes. */
object ArqIcons {
    val Mic=icon("Mic",solid="M9,5a3,3 0,0 1,6 0v7a3,3 0,0 1,-6 0Z",line="M5,11v1a7,7 0,0 0,14 0v-1M12,19v3M9,22h6")
    val ThumbUp=icon("Helpful",line="M8 10L12 3Q15 2 15 5L14 9H19Q22 9 21 12L19 19Q19 21 17 21H8ZM3 10H6V21H3Z")
    val ThumbDown=icon("Not helpful",line="M8 14L12 21Q15 22 15 19L14 15H19Q22 15 21 12L19 5Q19 3 17 3H8ZM3 3H6V14H3Z")
    val Delete=icon("Delete",line="M4,6h16M9,6V3h6v3M6,6l1,15h10l1,-15M10,10v7M14,10v7")
    private fun icon(name:String,solid:String="",line:String=""):ImageVector {
        val b=ImageVector.Builder(name,24.dp,24.dp,24f,24f)
        if(solid.isNotEmpty())b.addPath(PathParser().parsePathString(solid).toNodes(),pathFillType=PathFillType.EvenOdd,fill=SolidColor(Color.Black))
        if(line.isNotEmpty())b.addPath(PathParser().parsePathString(line).toNodes(),fill=null,stroke=SolidColor(Color.Black),strokeLineWidth=1.8f,strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)
        return b.build()
    }
    val Home=icon("Home","M3 11 Q3 9 5 8 L10 4 Q12 2.5 14 4 L19 8 Q21 9 21 11 L21 18 Q21 21 18 21 L15 21 L15 15 Q15 13 12 13 Q9 13 9 15 L9 21 L6 21 Q3 21 3 18 Z")
    val AccountBalanceWallet=icon("Wallet","M5 5 L18 5 Q21 5 21 8 L21 9 L16 9 Q12 9 12 13 Q12 17 16 17 L21 17 L21 18 Q21 21 18 21 L5 21 Q2 21 2 18 L2 7 Q2 4 5 3 L17 2 L17 3 L5 5 Z M16 11 L22 11 L22 15 L16 15 Q14 15 14 13 Q14 11 16 11 Z M16 12 L16 14 L18 14 L18 12 Z")
    val BarChart=icon("Insight","M4 13 Q2 13 2 15 L2 20 Q2 22 4 22 L6 22 Q8 22 8 20 L8 15 Q8 13 6 13 Z M11 8 Q9 8 9 10 L9 20 Q9 22 11 22 L13 22 Q15 22 15 20 L15 10 Q15 8 13 8 Z M18 2 Q16 2 16 4 L16 20 Q16 22 18 22 L20 22 Q22 22 22 20 L22 4 Q22 2 20 2 Z")
    val SwapHoriz=icon("Transactions",line="M3 8 L20 8 L16 4 M20 16 L3 16 L7 20")
    val CurrencyExchange=SwapHoriz
    val MoreHoriz=icon("More","M3 10 A2 2 0 1 0 3 14 A2 2 0 1 0 3 10 Z M12 10 A2 2 0 1 0 12 14 A2 2 0 1 0 12 10 Z M21 10 A2 2 0 1 0 21 14 A2 2 0 1 0 21 10 Z")
    val Add=icon("Add",line="M12 5 L12 19 M5 12 L19 12")
    val Close=icon("Close",line="M6 6 L18 18 M18 6 L6 18")
    val ChevronRight=icon("Right",line="M9 5 L16 12 L9 19")
    val ChevronLeft=icon("Left",line="M15 5 L8 12 L15 19")
    val ExpandMore=icon("Expand",line="M5 9 L12 16 L19 9")
    val ArrowBack=icon("Back",line="M20 12 L4 12 M10 5 L3 12 L10 19")
    val ArrowForward=icon("Forward",line="M4 12 L20 12 M14 5 L21 12 L14 19")
    val NorthEast=icon("Outgoing",line="M5 19 L19 5 M9 5 L19 5 L19 15")
    val SouthWest=icon("Incoming",line="M19 5 L5 19 M5 9 L5 19 L15 19")
    val NorthWest=icon("Up left",line="M19 19 L5 5 M5 15 L5 5 L15 5")
    val SouthEast=icon("Down right",line="M5 5 L19 19 M9 19 L19 19 L19 9")
    val Menu=icon("Menu",line="M4 6 L20 6 M4 12 L20 12 M4 18 L15 18")
    val Search=icon("Search","M10 2 A8 8 0 1 0 10 18 A8 8 0 1 0 10 2 Z M10 5 A5 5 0 1 1 10 15 A5 5 0 1 1 10 5 Z", "M17 17 L22 22")
    val Edit=icon("Edit","M3 17 L3 21 L7 21 L19 9 L15 5 Z M17 3 Q19 1 21 3 Q23 5 21 7 L20 8 L16 4 Z")
    val AccountBalance=icon("Bank","M3 9 L21 9 Q23 7 20 6 L13 2 Q12 1.5 11 2 L4 6 Q1 7 3 9 Z M4 11 L7 11 L7 18 L4 18 Z M10.5 11 L13.5 11 L13.5 18 L10.5 18 Z M17 11 L20 11 L20 18 L17 18 Z M3 20 L21 20 Q23 21 21 23 L3 23 Q1 22 3 20 Z")
    val ShoppingBag=icon("Shopping","M5 7 L19 7 Q21 7 21 10 L21 19 Q21 22 18 22 L6 22 Q3 22 3 19 L3 10 Q3 7 5 7 Z M8 10 L8 12 L16 12 L16 10 Z", "M8 7 L8 6 Q8 2 12 2 Q16 2 16 6 L16 7")
    val ShoppingBasket=ShoppingBag
    val Restaurant=icon("Dining",line="M4 3 L4 8 Q4 12 8 12 Q12 12 12 8 L12 3 M8 3 L8 21 M20 3 Q15 6 16 12 L20 12 M20 3 L20 21")
    val DirectionsCar=icon("Transport","M6 4 Q4 4 3 7 L1 14 L1 19 Q1 21 3 21 Q5 21 5 19 L19 19 Q19 21 21 21 Q23 21 23 19 L23 14 L21 7 Q20 4 18 4 Z M7 6 L17 6 Q19 6 20 11 L4 11 Q5 6 7 6 Z M4 14 L8 14 L8 16 L4 16 Z M16 14 L20 14 L20 16 L16 16 Z")
    val CalendarMonth=icon("Calendar","M5 4 L19 4 Q22 4 22 7 L22 19 Q22 22 19 22 L5 22 Q2 22 2 19 L2 7 Q2 4 5 4 Z M5 9 L19 9 L19 11 L5 11 Z M6 14 L9 14 L9 17 L6 17 Z M11 14 L14 14 L14 17 L11 17 Z", "M7 2 L7 5 M17 2 L17 5")
    val Event=CalendarMonth
    val CameraAlt=icon("Camera","M4 6 L7 6 L9 3 L15 3 L17 6 L20 6 Q23 6 23 9 L23 19 Q23 22 20 22 L4 22 Q1 22 1 19 L1 9 Q1 6 4 6 Z M12 9 A5 5 0 1 0 12 19 A5 5 0 1 0 12 9 Z M12 11 A3 3 0 1 1 12 17 A3 3 0 1 1 12 11 Z")
    val QrCodeScanner=icon("Scan",line="M8 3 L3 3 L3 8 M16 3 L21 3 L21 8 M3 16 L3 21 L8 21 M16 21 L21 21 L21 16 M7 8 L17 8 M7 12 L17 12 M7 16 L13 16")
    val DocumentScanner=QrCodeScanner
    val Description=icon("Document","M6 2 L15 2 L21 8 L21 20 Q21 23 18 23 L6 23 Q3 23 3 20 L3 5 Q3 2 6 2 Z M7 10 L17 10 L17 12 L7 12 Z M7 15 L15 15 L15 17 L7 17 Z")
    val Rule=Description
    val PieChart=icon("Budget","M10 2 A10 10 0 1 0 22 14 L10 14 Z M13 1 L13 11 L23 11 Q22 2 13 1 Z")
    val DonutSmall=PieChart
    val PlayCircle=icon("Play","M12 1 A11 11 0 1 0 12 23 A11 11 0 1 0 12 1 Z M9 7 L18 12 L9 17 Z")
    val PhotoLibrary=icon("Photos","M6 3 L19 3 Q22 3 22 6 L22 19 Q22 22 19 22 L6 22 Q3 22 3 19 L3 6 Q3 3 6 3 Z M6 18 L10 11 L14 16 L17 12 L20 18 Z M17 6 A2 2 0 1 0 17 10 A2 2 0 1 0 17 6 Z")
    val Lock=icon("Lock","M6 9 L18 9 Q21 9 21 12 L21 20 Q21 23 18 23 L6 23 Q3 23 3 20 L3 12 Q3 9 6 9 Z M12 13 A2 2 0 1 0 12 17 A2 2 0 1 0 12 13 Z", "M7 9 L7 6 Q7 1 12 1 Q17 1 17 6 L17 9")
    val Fingerprint=icon("Fingerprint",line="M3 10 Q3 2 12 2 Q21 2 21 10 M6 12 Q6 6 12 6 Q18 6 18 12 L18 16 M9 20 L9 12 Q9 9 12 9 Q15 9 15 12 L15 19 M12 12 L12 22 M3 13 L3 17 M6 15 L6 20 M21 13 L21 17")
    val Flag=icon("Goal","M5 3 Q10 0 14 3 Q17 5 22 2 L22 14 Q17 17 13 14 Q9 12 5 15 Z","M4 2 L4 22")
    val Savings=icon("Savings","M5 6 L19 6 Q22 6 22 10 L22 18 Q22 22 18 22 L6 22 Q2 22 2 18 L2 10 Q2 6 5 6 Z M8 9 L16 9 L16 11 L8 11 Z M12 14 A3 3 0 1 0 12 20 A3 3 0 1 0 12 14 Z","M7 3 L17 3")
    val Handshake=icon("Loan",line="M2 8 L6 4 L10 5 M22 8 L18 4 L13 5 L8 10 Q7 13 10 13 L13 10 L19 16 L15 21 L5 13 M2 8 L5 13 M22 8 L19 16")
    val Category=icon("Category","M3 2 L9 2 Q11 2 11 4 L11 9 Q11 11 9 11 L3 11 Q1 11 1 9 L1 4 Q1 2 3 2 Z M16 2 A5 5 0 1 0 16 12 A5 5 0 1 0 16 2 Z M6 13 A5 5 0 1 0 6 23 A5 5 0 1 0 6 13 Z M15 14 L21 14 Q23 14 23 16 L23 21 Q23 23 21 23 L15 23 Q13 23 13 21 L13 16 Q13 14 15 14 Z")
    val Settings=icon("Settings","M10 1 L14 1 L15 4 L17 5 L20 4 L22 8 L20 10 L20 14 L22 16 L20 20 L17 19 L15 20 L14 23 L10 23 L9 20 L7 19 L4 20 L2 16 L4 14 L4 10 L2 8 L4 4 L7 5 L9 4 Z M12 7 A5 5 0 1 0 12 17 A5 5 0 1 0 12 7 Z")
    val Tune=icon("Tune",line="M3 6 L21 6 M3 12 L21 12 M3 18 L21 18 M7 3 L7 9 M17 9 L17 15 M10 15 L10 21")
    val History=icon("History",line="M4 7 Q10 0 18 5 Q25 12 18 20 Q9 26 3 17 M3 3 L3 9 L9 9 M12 7 L12 13 L16 15")
    val Visibility=icon("Visible",line="M2 12 Q12 -1 22 12 Q12 25 2 12 Z M12 8 A4 4 0 1 0 12 16 A4 4 0 1 0 12 8")
    val VisibilityOff=icon("Hidden",line="M3 3 L21 21 M7 5 Q16 2 22 12 L18 17 M3 9 L2 12 Q8 20 15 18")
    val Bolt=icon("Utilities","M13 1 L3 14 L11 14 L9 23 L21 9 L13 9 Z")
    val Flashlight=icon("Flashlight",solid="M6 2H18V6L15 10V21Q15 23 13 23H11Q9 23 9 21V10L6 6Z M10 13H14V16H10Z",line="M6 6H18")
    val AutoAwesome=icon("Assistant","M12 1 Q13 10 23 12 Q13 13 12 23 Q11 13 1 12 Q11 10 12 1 Z")
    val TrackChanges=icon("Target",line="M13 3 A9 9 0 1 0 21 12 M12 8 A4 4 0 1 0 16 12 M12 12 L20 4 M16 5 L17 1 L20 4 L23 5 L19 8 L16 8 Z")
    val MoreVert=icon("More options","M12 3 A2 2 0 1 0 12 7 A2 2 0 1 0 12 3 M12 10 A2 2 0 1 0 12 14 A2 2 0 1 0 12 10 M12 17 A2 2 0 1 0 12 21 A2 2 0 1 0 12 17")
    val Person=icon("Personal","M12 2 A4 4 0 1 0 12 10 A4 4 0 1 0 12 2 M4 22 L4 18 Q4 12 12 12 Q20 12 20 18 L20 22 Z")
    val Paw=icon("Pets","M12 11 Q15 11 16 14 Q22 20 17 22 Q14 21 12 21 Q10 21 7 22 Q2 20 8 14 Q9 11 12 11 M5 7 A3 4 0 1 0 5 15 A3 4 0 1 0 5 7 M10 1 A2.5 4 0 1 0 10 9 A2.5 4 0 1 0 10 1 M16 2 A2.5 4 0 1 0 16 10 A2.5 4 0 1 0 16 2 M21 8 A2.5 3.5 0 1 0 21 15 A2.5 3.5 0 1 0 21 8")
    val Heart=icon("Charity","M12 21 Q1 14 1 8 Q1 1 8 3 Q11 4 12 7 Q13 4 16 3 Q23 1 23 8 Q23 14 12 21 Z")
    val Family=icon("Family","M6 3 A3 3 0 1 0 6 9 A3 3 0 1 0 6 3 M18 3 A3 3 0 1 0 18 9 A3 3 0 1 0 18 3 M1 20 L1 14 Q1 10 6 10 L8 11 L8 20 Z M23 20 L23 14 Q23 10 18 10 L16 11 L16 20 Z M12 11 A2.5 2.5 0 1 0 12 16 A2.5 2.5 0 1 0 12 11 M9 22 L9 19 Q9 17 12 17 Q15 17 15 19 L15 22 Z")
    val Health=icon("Health","M5 3 L19 3 Q22 3 22 6 L22 19 Q22 22 19 22 L5 22 Q2 22 2 19 L2 6 Q2 3 5 3 Z M10 7 L10 10 L7 10 L7 14 L10 14 L10 17 L14 17 L14 14 L17 14 L17 10 L14 10 L14 7 Z")
    val Book=icon("Education","M2 3 Q8 2 11 5 L11 22 Q7 19 2 20 Z M13 5 Q17 2 22 3 L22 20 Q17 19 13 22 Z")
    val Receipt=icon("Fees","M4 1 L7 3 L10 1 L13 3 L16 1 L20 3 L20 23 L17 21 L14 23 L11 21 L8 23 L4 21 Z M7 7 L17 7 L17 9 L7 9 Z M7 12 L17 12 L17 14 L7 14 Z M7 17 L13 17 L13 19 L7 19 Z")
    val Work=icon("Salary","M4 7 L20 7 Q23 7 23 10 L23 20 Q23 22 20 22 L4 22 Q1 22 1 20 L1 10 Q1 7 4 7 Z M10 11 L14 11 L14 14 L10 14 Z",line="M7 7 L7 3 L17 3 L17 7")
    val Business=icon("Business","M3 2 L15 2 L15 9 L21 9 L21 22 L12 22 L12 17 L8 17 L8 22 L3 22 Z M6 5 L6 8 L9 8 L9 5 Z M11 5 L11 8 L13 8 L13 5 Z M6 11 L6 14 L9 14 L9 11 Z M16 12 L16 15 L19 15 L19 12 Z")
    val TrendingUp=icon("Growth",line="M2 18 L9 11 L14 15 L22 5 M15 5 L22 5 L22 12")
}
