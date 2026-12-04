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
  type symbolList =
    js.Array[vscode.DocumentSymbol] // simplified to only DocumentSymbol, no SymbolInformation

  type providerF = vscode.ProviderResult[symbolList]

  type documentSymbolProviderT = js.Function3[
    vscode.TextDocument,
    vscode.CancellationToken,
    ProvideDocumentSymbolsSignature,
    providerF
  ]

  def mMiddlewareDemo1(): Middleware = {

    val middleware = Middleware()

    middleware.documentSymbolsFilter(s => !s.name.startsWith("_"))
  }

  // the typings converter is problematic(this should be vscode.TextDocument,not unit)
  // so this is not working: Middleware().setProvideDocumentSymbols(provideDocumentSymbols)

  /** provides helper functions to set up and filter document symbols in the middleware
    */
  extension (middleware: Middleware) {

    /** Sets up the provideDocumentSymbols middleware function
      */
    def documentSymbolsSetup(
        provideDocumentSymbols: documentSymbolProviderT
    ): Middleware = {
      middleware
        .asInstanceOf[js.Dynamic]
        .updateDynamic("provideDocumentSymbols")(provideDocumentSymbols)
      middleware
    }

    /** helper function to filter document symbols based on the provided filter function
      *
      * @param filter
      * @return
      *   the new middleware with the filter
      */
    def documentSymbolsFilter(
        filter: vscode.DocumentSymbol => Boolean
    ): Middleware = {
      val filtered: documentSymbolProviderT = (document, token, next) => {
        // must be cast to js function. typings for next is wrong previously
        val nextF =
          next.asInstanceOf[
            js.Function2[vscode.TextDocument, vscode.CancellationToken, providerF]
          ]
        val result = nextF(document, token)

        Promise
          .resolve(result.asInstanceOf[js.Array[vscode.DocumentSymbol]])
          .`then` { symbols_ =>
            val symbols = symbols_.asInstanceOf[js.Array[vscode.DocumentSymbol]]

            if (symbols == null || js.isUndefined(symbols))
              js.Array[js.Dynamic]()
            else
              symbols.filter(filter)
          }
          .asInstanceOf[providerF]
      }
      documentSymbolsSetup(filtered)
    }
  }
}
