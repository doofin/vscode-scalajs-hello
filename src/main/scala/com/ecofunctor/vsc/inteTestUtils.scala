package com.ecofunctor.vsc

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.concurrent.Promise
import scala.language.implicitConversions
import scala.scalajs.js
import scala.scalajs.js.timers.setTimeout
import scala.scalajs.js
import scala.scalajs.js.Thenable

import typings.node.nodeColonfsMod
import typings.std.PromiseLike
import typings.std.PromiseLike.PromiseLikeOps
import typings.vscode.mod as vscode

/** contains utility functions for integration tests with VS Code and Scala.js */
object inteTestUtils {
  import implicitConv.*
  object implicitConv {
    implicit def promiseLikeToFuture[A](p: PromiseLike[A]): Future[A] =
      p.toFuture
  }

  def createDocumentFixture(
      extension: vscode.Extension[_],
      fileName: String,
      source: String,
      prepare: () => Future[Unit]
  ): (Future[vscode.TextDocument], vscode.Uri) = {
    val workspace = vscode.workspace.workspaceFolders.toOption
      .flatMap(_.headOption)
      .getOrElse(throw new Exception("The integration test requires an open workspace."))
    val uri = vscode.Uri.joinPath(workspace.uri, fileName)
    nodeColonfsMod.writeFileSync(uri.fsPath, source)

    val document = prepare()
      .flatMap(_ => extension.activate())
      .flatMap(_ => vscode.workspace.openTextDocument(uri))
    (document, uri)
  }

  def deleteDocumentFixture(uri: vscode.Uri, additionalFiles: Seq[String] = Seq.empty): Unit = {
    nodeColonfsMod.unlinkSync(uri.fsPath)
    additionalFiles.foreach { path =>
      if (nodeColonfsMod.existsSync(path)) nodeColonfsMod.unlinkSync(path)
    }
  }

  /** Retrieves the code actions available at the specified position in the given document.
    * @return
    */
  def codeActionsAt(
      document: vscode.TextDocument,
      position: vscode.Position
  ): Future[Vector[vscode.CodeAction]] =
    vscExecResult[js.Array[vscode.CodeAction]](
      "vscode.executeCodeActionProvider",
      document.uri,
      new vscode.Range(position, position)
    ).map(_.toVector)

  /** Retrieves the code lenses available at the specified position in the given document.
    *
    * @return
    */
  def codeLense(
      document: vscode.TextDocument,
      position: vscode.Position
  ): Future[Vector[vscode.CodeLens]] =
    vscExecResult[js.Array[vscode.CodeLens]](
      "vscode.executeCodeLensProvider",
      document.uri,
      new vscode.Range(position, position)
    ).map(_.toVector)

  /** Executes a VS Code command and returns the result as a Future. */
  def vscExecResult[T](command: String, args: Any*): Future[T] = {
    vscode.commands
      .executeCommand[T](
        command,
        args: _*
      )
      .toFuture
  }

  /** This utility repeatedly evaluates a Future until a condition is met or a timeout occurs.
    *
    * @param read
    *   The Future to be evaluated repeatedly.
    * @param isReady
    *   A function that checks if the result of the Future satisfies the desired condition.
    * @param description
    *   A description of what is being waited for, used in the timeout error message.
    * @param attemptsRemaining
    *   The number of remaining attempts before timing out.
    * @return
    *   A Future that completes successfully when the condition is met or fails if the timeout
    *   occurs.
    */
  def eventually[A](
      read: => Future[A],
      isReady: A => Boolean,
      description: String,
      attemptsRemaining: Int = 120
  ): Future[A] =
    read.flatMap { value =>
      if (isReady(value)) Future.successful(value)
      else if (attemptsRemaining == 0)
        Future.failed(new AssertionError(s"Timed out waiting for $description"))
      else {
        val delay = Promise[Unit]()
        setTimeout(250)(delay.success(()))
        delay.future.flatMap(_ => eventually(read, isReady, description, attemptsRemaining - 1))
      }
    }

  /** Provides Scala.js bindings for Mocha test framework using js.Dynamic.
    *
    * This allows defining test suites and tests without requiring @js.native and @JSGlobal
    * annotations, and it's more idiomatic for Scala with curried functions.
    */
  object MochaTest {

    /** Defines a test suite with the given name and body.
      *
      * @param name
      * @param body
      */
    def suite(name: String)(body: () => Unit): Unit =
      js.Dynamic.global.suite(name, body)

    /** run a single test. should be used within a suite.
      *
      * @param name
      * @param body
      */
    def test(name: String)(body: () => Thenable[Unit]): Unit =
      js.Dynamic.global.test(name, body)

    /** simplified version of test that runs synchronously within a suite.
      *
      * @param name
      * @param body
      */
    def testSync(name: String)(body: () => Unit): Unit = {
      test(name)(() => {
        body()
        js.Promise.resolve(())
      })
    }
  }

}
