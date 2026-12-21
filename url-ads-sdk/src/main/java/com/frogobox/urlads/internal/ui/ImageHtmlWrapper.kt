package com.frogobox.urlads.internal.ui

/**
 * Generates a lightweight, zero-script HTML5 wrapper that renders a direct image URL
 * aspect-fit on a dark `#0B0D12` backdrop inside the hardened WebView.
 */
internal object ImageHtmlWrapper {

    fun buildHtml(
        imageUrl: String,
        clickUrl: String?,
        altText: String? = null
    ): String {
        val safeImageUrl = escapeHtmlAttribute(imageUrl)
        val safeAlt = escapeHtmlAttribute(altText?.takeIf { it.isNotBlank() } ?: "Advertisement")
        val imgTag = """<img src="$safeImageUrl" alt="$safeAlt" />"""
        val bodyContent = if (!clickUrl.isNullOrBlank()) {
            val safeClickUrl = escapeHtmlAttribute(clickUrl)
            """<a href="$safeClickUrl" aria-label="$safeAlt">$imgTag</a>"""
        } else {
            imgTag
        }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background-color: #0B0D12;
                  overflow: hidden;
                }
                body {
                  display: flex;
                  align-items: center;
                  justify-content: center;
                }
                a {
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  width: 100%;
                  height: 100%;
                  text-decoration: none;
                  -webkit-tap-highlight-color: transparent;
                }
                img {
                  max-width: 100%;
                  max-height: 100%;
                  width: auto;
                  height: auto;
                  object-fit: contain;
                  display: block;
                  user-select: none;
                  -webkit-user-select: none;
                }
              </style>
            </head>
            <body>$bodyContent</body>
            </html>
        """.trimIndent()
    }

    internal fun escapeHtmlAttribute(value: String): String {
        val sb = StringBuilder(value.length + 16)
        for (ch in value) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
