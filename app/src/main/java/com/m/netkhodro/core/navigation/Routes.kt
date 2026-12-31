package com.m.netkhodro.core.navigation

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val ONBOARDING = "onboarding"

    // Bottom navigation destinations
    const val HOME = "home"
    const val MAINTENANCE = "maintenance"
    const val EXPENSES = "expenses"
    const val REPORTS = "reports"
    const val PROFILE = "profile"

    // Secondary screens
    const val VEHICLE_FORM = "vehicle_form?vehicleId={vehicleId}"
    const val VEHICLE_PROFILE = "vehicle_profile/{vehicleId}"
    const val TIMELINE = "timeline/{vehicleId}"
    const val RECORD_FORM = "record_form?type={type}&recordId={recordId}"
    const val EXPENSE_FORM = "expense_form?expenseId={expenseId}"
    const val PART_FORM = "part_form"
    const val ODOMETER_FORM = "odometer_form"
    const val PLAN_FORM = "plan_form"
    const val INSPECTION_FORM = "inspection_form"
    const val CALENDAR = "calendar"
    const val ASSISTANT = "assistant"
    const val ACHIEVEMENTS = "achievements"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val HELP = "help"

    val bottomNavRoutes = setOf(HOME, MAINTENANCE, EXPENSES, REPORTS, PROFILE)

    fun vehicleForm(vehicleId: String? = null) = "vehicle_form?vehicleId=${vehicleId ?: ""}"
    fun vehicleProfile(vehicleId: String) = "vehicle_profile/$vehicleId"
    fun timeline(vehicleId: String) = "timeline/$vehicleId"
    fun recordForm(type: String, recordId: String? = null) = "record_form?type=$type&recordId=${recordId ?: ""}"
    fun expenseForm(expenseId: String? = null) = "expense_form?expenseId=${expenseId ?: ""}"
}
