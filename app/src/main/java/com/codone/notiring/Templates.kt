package com.codone.notiring

/** One-tap starting points shown when the user has no rules yet. */
data class Template(val title: String, val hint: String, val build: () -> Rule)

object Templates {
    val all: List<Template> = listOf(
        Template("Night emergency", "22:00–06:00, every day") { Rule.blank().copy(startMin = 22 * 60, endMin = 6 * 60) },
        Template("Work hours", "09:00–18:00, Mon–Fri") {
            Rule.blank().copy(startMin = 9 * 60, endMin = 18 * 60, days = 0b0011111)
        },
        Template("Family, always", "All day, every day") {
            Rule.blank().copy(startMin = 0, endMin = 0)
        },
        Template("Weekend only", "All day Saturday and Sunday") {
            Rule.blank().copy(startMin = 0, endMin = 0, days = 0b1100000)
        }
    )
}
