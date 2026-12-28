package io.github.gc3.myourai.ui.chat

/** A reply with its Markdown bold marks and heading signs taken out, and where the bold goes. */
data class Marked(val text: String, val bold: List<IntRange>)

private val HEADING = Regex("#{1,6} +(.*)")
private val BOLD = Regex("\\*\\*(?=\\S)(.+?)(?<=\\S)\\*\\*")

fun marked(source: String): Marked {
    val out = StringBuilder()
    val bold = mutableListOf<IntRange>()
    var code = false
    source.split('\n').forEachIndexed { index, line ->
        if (index > 0) out.append('\n')
        if (line.trimStart().startsWith("```")) code = !code
        if (code) {
            out.append(line)
            return@forEachIndexed
        }
        val heading = HEADING.matchEntire(line)
        if (heading != null) {
            val start = out.length
            out.append(heading.groupValues[1].replace("**", ""))
            bold.add(start until out.length)
            return@forEachIndexed
        }
        var from = 0
        for (match in BOLD.findAll(line)) {
            out.append(line, from, match.range.first)
            val start = out.length
            out.append(match.groupValues[1])
            bold.add(start until out.length)
            from = match.range.last + 1
        }
        out.append(line, from, line.length)
    }
    return Marked(out.toString(), bold)
}
