package com.trin.stonks.data

enum class ChartPeriod(val label: String) {
    HOUR("Hour"),
    DAY("Today"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL_TIME("All Time")
}

enum class AllTimeGrouping(val label: String) {
    DAY("Daily"),
    WEEK("Weekly"),
    MONTH("Monthly"),
    YEAR("Yearly")
}
