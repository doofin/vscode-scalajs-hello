package vscextension

import typings.vscode.mod as vscode
import typings.vscodeLanguageclient.libCommonClientMod.Middleware
import typings.vscodeLanguageclient.libCommonDocumentSymbolMod.DocumentSymbolMiddleware

import scala.scalajs.js
import scala.scalajs.js.Promise
import typings.std.PromiseLike
import scala.scalajs.js.UndefOr

/** middleware is used to customize the output of the language client, able to filter and modify the
  * results of various LSP features.
  *
  * This providing custom document symbol handling
  */
object lspMiddleware {
  def mMiddleware() = {
    val middleware = Middleware()

    middleware
      .setProvideDocumentSymbols((thisArg: Unit, document, token, next) => {
        val result = next(thisArg, document, token)
        // val r: Promise[
        //   scala.scalajs.js.Array[vscode.DocumentSymbol | vscode.SymbolInformation] |
        //     PromiseLike[
        //       UndefOr[scala.scalajs.js.Array[vscode.DocumentSymbol | vscode.SymbolInformation]]
        //     ] | Unit
        // ] = Promise.resolve(result)

        js.Dynamic.global.Promise
          .resolve(result)
          .`then`((symbols: js.Any) =>
            if (symbols == null || js.isUndefined(symbols)) symbols
            else
              symbols
                .asInstanceOf[js.Array[js.Dynamic]]
                .filter((symbol: js.Dynamic) =>
                  !symbol.selectDynamic("name").asInstanceOf[String].startsWith("_")
                )
          )
          .asInstanceOf[
            vscode.ProviderResult[
              js.Array[vscode.DocumentSymbol | vscode.SymbolInformation]
            ]
          ]
      })
  }
}
