package vscextension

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
  def mMiddleware() = {
    // the typings converter is problematic(this should be vscode.TextDocument,not unit)
    // so this is not working: Middleware().setProvideDocumentSymbols(provideDocumentSymbols)
    val provideDocumentSymbols: js.Function3[
      vscode.TextDocument,
      vscode.CancellationToken,
      ProvideDocumentSymbolsSignature,
      vscode.ProviderResult[js.Array[vscode.DocumentSymbol]]
    ] = (document, token, next) => {
      val result = 
        next((), document, token)
      
      Promise
        .resolve(result)
        .`then`(symbol1 =>
          val symbols = symbol1.asInstanceOf[js.Array[vscode.DocumentSymbol]]
          
          Option(symbols) match
            case Some(value) => 
              symbols
              .filter(s=>
                !s.name.startsWith("_")
              )
            case None =>
              symbols
          
        )
        .asInstanceOf[
          vscode.ProviderResult[
            js.Array[vscode.DocumentSymbol ]
          ]
        ]
    }

    val middleware = Middleware().asInstanceOf[js.Dynamic]

    middleware.updateDynamic("provideDocumentSymbols")(provideDocumentSymbols)
    middleware.asInstanceOf[Middleware]
  }
}
