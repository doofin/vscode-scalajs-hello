package com.ecofunctor.vsc

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.concurrent.Promise
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.Thenable.Implicits.*
import scala.scalajs.js.timers.setTimeout

import typings.node.{nodeColonfsMod, osMod, pathMod}
import typings.vscode.mod as vscode
import munit.FunSuite

class CompletionItemProviderIntegrationTest extends FunSuite {
  test("completion item providers offer plaintext examples and console members") {
    val extension =
      vscode.extensions.getExtension[js.Any]("test.vscode-scalajs-hello")
    assert(extension.isDefined, "Scala.js extension was not found")

    val tempFile =
      pathMod.join(osMod.tmpdir(), s"scalajs-completion-${js.Date.now().toLong}.txt")
    nodeColonfsMod.writeFileSync(tempFile, "console.")
    val uri = vscode.Uri.file(tempFile)
    val expectedLabels =
      Set(
        "Hello from Scala.js",
        "Greeting snippet",
        "console",
        "new",
        "log",
        "warn",
        "error"
      )

    extension.get
      .activate()
      .toFuture
      .flatMap(_ => vscode.workspace.openTextDocument(uri).toFuture)
      .flatMap { _ =>
        eventually(
          completionLabels(uri, new vscode.Position(0, 8), "."),
          expectedLabels.subsetOf,
          "plaintext completion items"
        )
      }
      .map(labels => assert(expectedLabels.subsetOf(labels)))
      .andThen { case _ => nodeColonfsMod.unlinkSync(tempFile) }
  }

  private def completionLabels(
      uri: vscode.Uri,
      position: vscode.Position,
      triggerCharacter: String
  ): Future[Set[String]] =
    vscode.commands
      .executeCommand[js.Dynamic](
        "vscode.executeCompletionItemProvider",
        uri,
        position,
        triggerCharacter
      )
      .toFuture
      .map { result =>
        val items =
          if (js.Array.isArray(result))
            result.asInstanceOf[js.Array[js.Dynamic]]
          else result.selectDynamic("items").asInstanceOf[js.Array[js.Dynamic]]
        items.iterator.map(_.selectDynamic("label").asInstanceOf[String]).toSet
      }

  private def eventually[A](
      read: => Future[A],
      isReady: A => Boolean,
      description: String,
      attemptsRemaining: Int = 40
  ): Future[A] =
    read.flatMap { value =>
      if (isReady(value)) Future.successful(value)
      else if (attemptsRemaining == 0)
        Future.failed(new AssertionError(s"Timed out waiting for $description"))
      else {
        val delay = Promise[Unit]()
        setTimeout(50)(delay.success(()))
        delay.future.flatMap(_ =>
          eventually(read, isReady, description, attemptsRemaining - 1)
        )
      }
    }
}
