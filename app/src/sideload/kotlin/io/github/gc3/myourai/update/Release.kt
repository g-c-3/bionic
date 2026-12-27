package io.github.gc3.myourai.update

/** The version code behind a release tag such as v1.2.3, the reverse of the build's naming. */
fun releaseCode(tag: String): Long? {
    val (hundreds, tens, ones) = Regex("v(\\d{1,6})\\.(\\d)\\.(\\d)").matchEntire(tag)?.destructured ?: return null
    return hundreds.toLong() * 100 + tens.toLong() * 10 + ones.toLong()
}
