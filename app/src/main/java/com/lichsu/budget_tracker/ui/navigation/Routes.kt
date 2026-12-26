package com.lichsu.budget_tracker.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object Home

@Serializable
data object MainTabs

@Serializable
data object Recurring

@Serializable
data class TransactionForm(val id: Long? = null, val duplicate: Boolean = false)

@Serializable
data object Categories
