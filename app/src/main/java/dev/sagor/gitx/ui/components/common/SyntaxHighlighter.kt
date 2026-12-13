package dev.sagor.gitx.ui.components.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sagor.gitx.ui.theme.CodeTextStyle
import dev.sagor.gitx.ui.theme.LocalGlassPalette

object SyntaxHighlighter {

    private data class Palette(
        val text: Color,
        val keyword: Color,
        val string: Color,
        val number: Color,
        val comment: Color,
        val type: Color,
        val annotation: Color,
        val function: Color
    )

    private val darkPalette = Palette(
        text = Color(0xFFE2E8F0),
        keyword = Color(0xFFC084FC),
        string = Color(0xFF86EFAC),
        number = Color(0xFFFCA5A5),
        comment = Color(0xFF64748B),
        type = Color(0xFF67E8F9),
        annotation = Color(0xFFFDE047),
        function = Color(0xFF60A5FA)
    )

    private val lightPalette = Palette(
        text = Color(0xFF0F172A),
        keyword = Color(0xFF7C3AED),
        string = Color(0xFF15803D),
        number = Color(0xFFB91C1C),
        comment = Color(0xFF64748B),
        type = Color(0xFF0369A1),
        annotation = Color(0xFFB45309),
        function = Color(0xFF1D4ED8)
    )

    private val keywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "enum", "sealed", "data",
        "suspend", "inline", "override", "private", "public", "internal", "protected",
        "return", "if", "else", "when", "for", "while", "do", "break", "continue",
        "import", "package", "try", "catch", "finally", "throw", "true", "false", "null",
        "def", "async", "await", "function", "const", "let", "export", "default", "from",
        "struct", "impl", "trait", "fn", "pub", "mod", "use", "match", "mut", "ref",
        "func", "chan", "go", "defer", "select", "type", "switch", "case", "void", "int",
        "long", "float", "double", "boolean", "string", "char", "static", "final", "new",
        "extends", "implements", "this", "super", "throws", "yield", "lambda", "with",
        "as", "in", "is", "not", "and", "or", "self", "None", "True", "False", "SELECT",
        "FROM", "WHERE", "INSERT", "UPDATE", "DELETE", "JOIN", "CREATE", "TABLE", "ON",
        "FROM", "RUN", "COPY", "WORKDIR", "CMD", "ENTRYPOINT", "ENV", "EXPOSE", "ARG"
    )

    fun detectLanguage(fileName: String): String {
        val lower = fileName.lowercase()
        val ext = lower.substringAfterLast('.', "")
        return when {
            lower == "dockerfile" || ext == "dockerfile" -> "Dockerfile"
            lower == "makefile" -> "Make"
            ext in listOf("kt", "kts") -> "Kotlin"
            ext == "java" -> "Java"
            ext == "py" -> "Python"
            ext in listOf("ts", "tsx") -> "TypeScript"
            ext in listOf("js", "jsx", "mjs", "cjs") -> "JavaScript"
            ext == "rs" -> "Rust"
            ext == "go" -> "Go"
            ext in listOf("c", "h") -> "C"
            ext in listOf("cpp", "cc", "cxx", "hpp") -> "C++"
            ext == "cs" -> "C#"
            ext == "swift" -> "Swift"
            ext == "dart" -> "Dart"
            ext == "rb" -> "Ruby"
            ext == "php" -> "PHP"
            ext in listOf("html", "htm") -> "HTML"
            ext in listOf("css", "scss", "less") -> "CSS"
            ext == "xml" -> "XML"
            ext in listOf("json", "jsonc") -> "JSON"
            ext in listOf("yml", "yaml") -> "YAML"
            ext == "toml" -> "TOML"
            ext == "sql" -> "SQL"
            ext in listOf("sh", "bash", "zsh") -> "Shell"
            ext == "md" -> "Markdown"
            ext == "groovy" || ext == "gradle" -> "Gradle"
            ext == "scala" -> "Scala"
            ext == "hs" -> "Haskell"
            ext == "ex" || ext == "exs" -> "Elixir"
            ext == "lua" -> "Lua"
            ext == "r" -> "R"
            ext == "pl" -> "Perl"
            ext == "proto" -> "Protobuf"
            ext == "graphql" || ext == "gql" -> "GraphQL"
            ext == "nix" -> "Nix"
            ext == "zig" -> "Zig"
            ext == "tf" -> "Terraform"
            ext == "ps1" -> "PowerShell"
            ext == "vue" -> "Vue"
            ext == "svelte" -> "Svelte"
            ext in listOf("m", "mm") -> "Objective-C"
            ext in listOf("asm", "s") -> "Assembly"
            ext in listOf("diff", "patch") -> "Diff"
            else -> "Text"
        }
    }

    fun highlight(
        code: String,
        language: String,
        isDark: Boolean,
        searchQuery: String = "",
        highlightBg: Color = Color(0x66F59E0B)
    ): AnnotatedString {
        val pal = if (isDark) darkPalette else lightPalette
        if (code.length > 150_000) {
            return AnnotatedString(code)
        }
        return buildAnnotatedString {
            val lines = code.split('\n')
            lines.forEachIndexed { idx, line ->
                appendHighlightedLine(line, language, pal)
                if (idx < lines.lastIndex) append('\n')
            }
            if (searchQuery.isNotBlank()) {
                var start = 0
                while (true) {
                    val found = code.indexOf(searchQuery, start, ignoreCase = true)
                    if (found < 0) break
                    addStyle(
                        style = SpanStyle(background = highlightBg, fontWeight = FontWeight.Bold),
                        start = found,
                        end = found + searchQuery.length
                    )
                    start = found + searchQuery.length
                }
            }
        }
    }

    private fun AnnotatedString.Builder.appendHighlightedLine(
        line: String,
        language: String,
        pal: Palette
    ) {
        val trimmed = line.trimStart()
        if (trimmed.startsWith("//") ||
            (trimmed.startsWith("#") && language in setOf("Python", "YAML", "TOML", "Shell", "Ruby", "Dockerfile", "Make", "Nix", "R", "Perl")) ||
            trimmed.startsWith("--") && language in setOf("SQL", "Lua", "Haskell")
        ) {
            withStyle(SpanStyle(color = pal.comment, fontStyle = FontStyle.Italic)) {
                append(line)
            }
            return
        }

        if (language == "YAML" && trimmed.contains(":")) {
            val colonIdx = line.indexOf(':')
            if (colonIdx > 0) {
                withStyle(SpanStyle(color = pal.type, fontWeight = FontWeight.Medium)) {
                    append(line.substring(0, colonIdx))
                }
                withStyle(SpanStyle(color = pal.text)) {
                    append(":")
                }
                appendTokens(line.substring(colonIdx + 1), pal)
                return
            }
        }

        appendTokens(line, pal)
    }

    private fun AnnotatedString.Builder.appendTokens(text: String, pal: Palette) {
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            when {
                c == '"' || c == '\'' || c == '`' -> {
                    val quote = c
                    var j = i + 1
                    while (j < n) {
                        if (text[j] == '\\' && j + 1 < n) {
                            j += 2
                        } else if (text[j] == quote) {
                            j++
                            break
                        } else {
                            j++
                        }
                    }
                    withStyle(SpanStyle(color = pal.string)) {
                        append(text.substring(i, j))
                    }
                    i = j
                }
                c == '@' -> {
                    var j = i + 1
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                    withStyle(SpanStyle(color = pal.annotation)) {
                        append(text.substring(i, j))
                    }
                    i = j
                }
                c == '/' && i + 1 < n && text[i + 1] == '/' -> {
                    withStyle(SpanStyle(color = pal.comment, fontStyle = FontStyle.Italic)) {
                        append(text.substring(i))
                    }
                    i = n
                }
                c.isDigit() -> {
                    var j = i + 1
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '.' || text[j] == '_')) j++
                    withStyle(SpanStyle(color = pal.number)) {
                        append(text.substring(i, j))
                    }
                    i = j
                }
                c.isLetter() || c == '_' -> {
                    var j = i + 1
                    while (j < n && (text[j].isLetterOrDigit() || text[j] == '_')) j++
                    val word = text.substring(i, j)
                    val style = when {
                        word in keywords -> SpanStyle(color = pal.keyword, fontWeight = FontWeight.SemiBold)
                        word.first().isUpperCase() -> SpanStyle(color = pal.type)
                        j < n && text[j] == '(' -> SpanStyle(color = pal.function)
                        else -> SpanStyle(color = pal.text)
                    }
                    withStyle(style) { append(word) }
                    i = j
                }
                else -> {
                    withStyle(SpanStyle(color = pal.text)) { append(c) }
                    i++
                }
            }
        }
    }
}

@Composable
fun CodeHighlighterView(
    code: String,
    filename: String,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 12,
    showLineNumbers: Boolean = true,
    wordWrap: Boolean = true
) {
    val palette = LocalGlassPalette.current
    val language = remember(filename) { SyntaxHighlighter.detectLanguage(filename) }
    val lines = remember(code) { code.lines() }
    val scrollModifier = if (wordWrap) Modifier else Modifier.horizontalScroll(rememberScrollState())

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(scrollModifier)
    ) {
        lines.forEachIndexed { idx, lineText ->
            val highlighted = remember(lineText, language, palette.isDark) {
                SyntaxHighlighter.highlight(lineText, language, palette.isDark)
            }
            Row(modifier = Modifier.padding(vertical = 1.dp)) {
                if (showLineNumbers) {
                    Text(
                        text = (idx + 1).toString().padStart(3),
                        style = CodeTextStyle.copy(fontSize = fontSizeSp.sp),
                        color = palette.textMuted
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = highlighted,
                    style = CodeTextStyle.copy(
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.4f).sp
                    ),
                    softWrap = wordWrap
                )
            }
        }
    }
}
