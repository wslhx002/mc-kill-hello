package com.minebox.launcher.util

import android.os.Build
import com.minebox.launcher.data.model.Rule

object Rules {
    private val osName = "linux"
    private val osArch: String = when {
        Build.SUPPORTED_ABIS.any { it == "arm64-v8a" } -> "arm64"
        Build.SUPPORTED_ABIS.any { it == "armeabi-v7a" } -> "arm32"
        Build.SUPPORTED_ABIS.any { it == "x86_64" } -> "x86_64"
        else -> "x86"
    }

    fun allows(rules: List<Rule>): Boolean {
        if (rules.isEmpty()) return true
        var allowed = false
        for (rule in rules) {
            if (matches(rule)) {
                allowed = rule.action == "allow"
            }
        }
        return allowed
    }

    private fun matches(rule: Rule): Boolean {
        val os = rule.os
        if (os != null) {
            if (os.name != null && os.name != osName) return false
            if (os.arch != null && os.arch != osArch) return false
        }
        rule.features?.forEach { (_, value) ->
            // 启动器目前只支持“特性关闭”的规则
            if (value) return false
        }
        return true
    }
}
