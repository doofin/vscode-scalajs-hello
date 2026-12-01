package com.ecofunctor.vsc

import scala.scalajs.js
import scala.scalajs.js.JSConverters.*

import typings.vscode.mod as vscode

import facade.vscodeUtils.*

/** Demonstrates basic completion items and context-sensitive suggestions in plaintext documents. */
object completionItemProvider {
  private type CompletionResult =
    vscode.ProviderResult[
      js.Array[vscode.CompletionItem] | vscode.CompletionList[vscode.CompletionItem]
    ]

  def register(context: vscode.ExtensionContext): Unit = {
    // Show examples of plain text, snippets, commit characters, and commands that retrigger suggestions.
    val examplesProvider = new vscode.CompletionItemProvider[vscode.CompletionItem] {
      override def provideCompletionItems(
          _document: vscode.TextDocument,
          _position: vscode.Position,
          _token: vscode.CancellationToken,
          _context: vscode.CompletionContext
      ): CompletionResult = {
        val simple = new vscode.CompletionItem("Hello from Scala.js")

        val snippet = new vscode.CompletionItem("Greeting snippet")
        snippet.insertText =
          new vscode.SnippetString("Good ${1|morning,afternoon,evening|}. Have a nice day!")
        val snippetDocs =
          new vscode.MarkdownString("Inserts a greeting with a selectable time of day.")
        snippetDocs.baseUri = vscode.Uri.parse("https://example.com/docs/")
        snippet.documentation = snippetDocs

        val console = new vscode.CompletionItem("console")
        console.commitCharacters = List(".").toJSArray
        console.documentation =
          new vscode.MarkdownString("Press `.` to trigger console member suggestions.")

        val keyword = new vscode.CompletionItem("new", vscode.CompletionItemKind.Keyword)
        keyword.insertText = "new "
        keyword.command = vscode.Command(
          command = "editor.action.triggerSuggest",
          title = "Show suggestions"
        )

        List(simple, snippet, console, keyword).toJSArray
      }
    }

    // Offer method completions only when the text immediately before the cursor ends with "console.".
    val consoleMembersProvider = new vscode.CompletionItemProvider[vscode.CompletionItem] {
      override def provideCompletionItems(
          document: vscode.TextDocument,
          position: vscode.Position,
          _token: vscode.CancellationToken,
          _context: vscode.CompletionContext
      ): CompletionResult = {
        val linePrefix =
          document.lineAt(position.line).text.substring(0, position.character.toInt)

        if (linePrefix.endsWith("con.")) {
          List("log", "warn", "error").map { label =>
            val item = new vscode.CompletionItem(label, vscode.CompletionItemKind.Method)
            item.detail = s"Method $label"
            item
          }.toJSArray
        } else js.undefined
      }
    }

    val prefixP = new vscode.CompletionItemProvider[vscode.CompletionItem] {
      override def provideCompletionItems(
          document: vscode.TextDocument,
          position: vscode.Position,
          _token: vscode.CancellationToken,
          _context: vscode.CompletionContext
      ): CompletionResult = {
        val linePrefix =
          document.lineAt(position.line).text.substring(0, position.character.toInt)

        // words that starts with a
        val itemsAprefix = Seq("aba", "abc", "abd", "abe")

        if (linePrefix.endsWith("a")) {
          itemsAprefix.map { label =>
            val item = new vscode.CompletionItem(label, vscode.CompletionItemKind.Method)
            item.detail = s"Method $label"
            item
          }.toJSArray
        } else js.undefined
      }
    }

    val triggerCharacters =
      ('a' to 'z').map(_.toString)

// below two need to be triggered manually in vscode command palette (trigger action)

    context.pushDisposable(
      vscode.languages
        registerCompletionItemProvider ("plaintext", examplesProvider, "a")
    )
    context.pushDisposable(
      vscode.languages.registerCompletionItemProvider("plaintext", prefixP, "a")
    )

    // this one triggers on "con." automatically
    context.pushDisposable(
      vscode.languages.registerCompletionItemProvider("plaintext", consoleMembersProvider, ".", ",")
    )
  }
}
