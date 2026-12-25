package ir.mehrdad32.jobber.data

import org.jsoup.Jsoup

/**
 * Converts provider HTML fragments to readable plain text without Android framework APIs.
 * Shared by all job providers and JVM unit tests.
 */
internal fun plainHtml(value: String): String {
    val body = Jsoup.parseBodyFragment(value).body()
    val output = StringBuilder()
    val blockTags = setOf("address", "article", "blockquote", "div", "h1", "h2", "h3",
        "h4", "h5", "h6", "li", "ol", "p", "section", "ul")

    fun appendNode(node: org.jsoup.nodes.Node) {
        when (node) {
            is org.jsoup.nodes.TextNode -> output.append(node.getWholeText())
            is org.jsoup.nodes.Element -> {
                val tag = node.normalName()
                if (tag == "br") {
                    output.append('\n')
                    return
                }
                val isBlock = tag in blockTags
                if (isBlock && output.isNotEmpty() && output.last() != '\n') output.append('\n')
                if (tag == "li") output.append("• ")
                node.childNodes().forEach(::appendNode)
                if (isBlock && (output.isEmpty() || output.last() != '\n')) output.append('\n')
            }
        }
    }

    body.childNodes().forEach(::appendNode)
    return output.toString()
        .replace('\u00A0', ' ')
        .replace(Regex("[\\t\\x0B\\f\\r ]+"), " ")
        .replace(Regex(" *\\n *"), "\n")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}
