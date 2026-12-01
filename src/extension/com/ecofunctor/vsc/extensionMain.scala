package com.ecofunctor.vsc

import scala.scalajs.js
import scala.scalajs.js.annotation.JSExportTopLevel

import typings.node.fsMod
import typings.node.fsMod.PathLike
import typings.vscode.mod as vscode

import facade.vscodeUtils.*

object extensionMain {

  /** The main entry for the extension, called when activated first time.
    */
  @JSExportTopLevel("activate") // Exports the function to javascript so that VSCode can load it
  def activate(context: vscode.ExtensionContext): Unit = {
    showMessageAndLog("congrats, your scala.js vscode extension is loaded")

    // register all commands
    commands.registerAllCommands(context)

    // show the current language of the document
    documentProps.showProps

    // register inline completions like github copilot
    inlineCompletions.registerInlineCompletions()

    // completion item provider examples
    completionItemProvider.register(context)

    // quick pick palette, like command palette
    // quickPick.showQuickPick()

    // code actions like quick fixes
    CodeActions.registerCodeActions(context)

    // semantic syntax highlighting for TODO markers in Scala files
    SyntaxHighlighting.register(context)

    // network requests
    // val url = "https://github.com/"
    // io.network.httpGet(url)
    // io.network.httpGetTyped(url)

    vscode.workspace.rootPath.foreach { projectRoot =>
      io.fileIO.createFile(projectRoot)
      val settingsPath = projectRoot + "/.vscode/settings.json"
      if (fsMod.existsSync(settingsPath.asInstanceOf[PathLike])) {
        val cfg = io.config.loadConfig(settingsPath)
        showMessageAndLog(s"config loaded: $cfg")
      } else {
        showMessageAndLog(s"workspace settings not found; skipping: $settingsPath")
      }
    }

    // language server client sample
    lsp.start(context)

    // webview
    // webview.showWebviewPanel()

    // show an icon in the status bar at the bottom
    statusBar.createStatusBarItem(context)

  }

}
