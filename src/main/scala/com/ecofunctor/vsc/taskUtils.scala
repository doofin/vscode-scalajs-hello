package com.ecofunctor.vsc

import java.util.concurrent.CancellationException

import scala.concurrent.ExecutionContext
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.concurrent.Promise
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*

import typings.vscode.mod as vscode

object taskUtils {

  /** Runs tasks in sequence, showing cancellable notification progress and stopping at the first
    * failure.
    */
  def runTasksWithProgress(
      tasks: Seq[vscode.Task],
      title: String
  ): Future[Seq[vscode.TaskProcessEndEvent]] = {
    val options = vscode
      .ProgressOptions(vscode.ProgressLocation.Notification)
      .setTitle(title)
      .setCancellable(true)

    vscode.window
      .withProgress[Seq[vscode.TaskProcessEndEvent]](
        options,
        (_, token) =>
          executeTasks(tasks, token).toJSPromise
            .asInstanceOf[typings.std.PromiseLike[Seq[vscode.TaskProcessEndEvent]]]
      )
      .toFuture
  }

  /** Executes tasks sequentially, stopping after a non-zero exit code or cancellation. */
  def executeTasks(
      remaining: Seq[vscode.Task],
      token: vscode.CancellationToken,
      completed: Seq[vscode.TaskProcessEndEvent] = Seq.empty
  ): Future[Seq[vscode.TaskProcessEndEvent]] =
    if (token.isCancellationRequested) Future.successful(completed)
    else
      remaining match {
        case Seq()        => Future.successful(completed)
        case task +: next =>
          executeTaskAndWait(task, token).flatMap { result =>
            val allCompleted = completed :+ result
            if (result.exitCode.toOption.contains(0))
              executeTasks(next, token, allCompleted)
            else Future.successful(allCompleted)
          }
      }

  /** Starts a task and completes when its process ends, or when starting it fails. */
  def executeTaskAndWait(
      task: vscode.Task,
      token: vscode.CancellationToken
  ): Future[vscode.TaskProcessEndEvent] = {
    if (token.isCancellationRequested)
      return Future.failed(new CancellationException("Task execution was cancelled."))

    val processEnded = Promise[vscode.TaskProcessEndEvent]()
    var execution: Option[vscode.TaskExecution] = None
    var pendingEndEvents = Vector.empty[vscode.TaskProcessEndEvent]

    val processSubscription = vscode.tasks.onDidEndTaskProcess(
      event =>
        execution match {
          case Some(active) if event.execution == active =>
            processEnded.trySuccess(event)
          case None if sameTask(event.execution.task, task) =>
            pendingEndEvents :+= event
          case _ => ()
        },
      js.undefined,
      js.undefined
    )
    val cancellationSubscription = token.onCancellationRequested({ _ =>
      execution.foreach(_.terminate())
    })

    vscode.tasks
      .executeTask(task)
      .toFuture
      .flatMap { active =>
        execution = Some(active)
        if (token.isCancellationRequested) active.terminate()
        pendingEndEvents.find(_.execution == active).foreach(processEnded.trySuccess)
        processEnded.future
      }
      .andThen { case _ =>
        processSubscription.dispose()
        cancellationSubscription.dispose()
      }
  }

  /** Terminates matching running tasks before starting the requested task.
    *
    * The returned future propagates task-start failures; the callback runs after VS Code starts it.
    */
  def startTask(
      task: vscode.Task,
      startCallback: () => Unit
  )(using ExecutionContext): Future[vscode.TaskExecution] =
    stopSameTask(task)
      .flatMap(_ => vscode.tasks.executeTask(task).toFuture)
      .map { execution =>
        startCallback()
        execution
      }

  private def sameTask(left: vscode.Task, right: vscode.Task): Boolean =
    left.name == right.name && left.definition.`type` == right.definition.`type`

  private def stopSameTask(task: vscode.Task)(using ExecutionContext): Future[Unit] =
    Future
      .sequence(
        vscode.tasks.taskExecutions
          .filter(execution => sameTask(execution.task, task))
          .toSeq
          .map(execution => Future(execution.terminate()))
      )
      .map(_ => ())

}
