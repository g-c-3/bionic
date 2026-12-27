package io.github.gc3.myourai

/** Text shown for the installed build, for example "0.0.3 (3)". */
fun versionLabel(name: String?, code: Long): String = "${name ?: "?"} ($code)"
