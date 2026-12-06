package com.minebox.launcher.data.util

import com.minebox.launcher.data.model.Rule
import com.minebox.launcher.data.model.RuleAction

object Rules {
    // Android is treated as "linux" for Minecraft library rule evaluation,
    // and all feature flags are considered false on this platform.
    fun applies(rules: List<Rule>?, features: Map<String, Boolean> = emptyMap()): Boolean {
        if (rules.isNullOrEmpty()) return true
        var allowed = false
        for (rule in rules) {
            val osMatch = rule.os?.name.let { osMatches(it) }
            val featureMatch = rule.features?.all { (k, v) -> (features[k] ?: false) == v } ?: true
            if (osMatch && featureMatch) {
                allowed = rule.action == RuleAction.ALLOW
            }
        }
        return allowed
    }

    private fun osMatches(name: String?): Boolean = when (name) {
        null -> true
        "linux" -> true
        else -> false
    }
}
