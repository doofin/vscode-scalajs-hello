package com.ecofunctor.vsc

import typings.vscode.mod as vscode
import typings.vscodeLanguageclient.libCommonClientMod.Middleware
import typings.vscodeLanguageclient.libCommonDocumentSymbolMod.ProvideDocumentSymbolsSignature

import scala.scalajs.js
import scala.scalajs.js.Promise

/** middleware is used to customize the output of the language client, able to filter and modify the
  * results of various LSP features.
  *
  * This providing custom document symbol handling
  */
object lspMiddleware {
  type symbolList = js.Array[vscode.DocumentSymbol]
  // type symbolList = js.Array[vscode.DocumentSymbol | vscode.SymbolInformation]
  type providerF = vscode.ProviderResult[symbolList]

  type documentSymbolProviderT = js.Function3[
    vscode.TextDocument,
    vscode.CancellationToken,
    ProvideDocumentSymbolsSignature,
    providerF
  ]

  def mMiddleware(): Middleware = {
    // the typings converter is problematic(this should be vscode.TextDocument,not unit)
    // so this is not working: Middleware().setProvideDocumentSymbols(provideDocumentSymbols)
    val provideDocumentSymbols: documentSymbolProviderT = (document, token, next) => {
      val result = next((), document, token)

      Promise
        .resolve(result)
        .`then` { symbols_ =>
          val symbols = symbols_.asInstanceOf[js.Array[vscode.DocumentSymbol]]

          if (symbols == null || js.isUndefined(symbols))
            js.Array[js.Dynamic]()
          else
            symbols
              .filter(s => !s.name.startsWith("_"))
        }
        .asInstanceOf[providerF]
    }

    val middleware = Middleware()

    middleware.documentSymbolsSetup(provideDocumentSymbols)
  }

  extension (middleware: Middleware) {
    def documentSymbolsSetup(
        provideDocumentSymbols: documentSymbolProviderT
    ): Middleware = {
      middleware
        .asInstanceOf[js.Dynamic]
        .updateDynamic("provideDocumentSymbols")(provideDocumentSymbols)
      middleware
    }
  }
}
