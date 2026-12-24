package com.ecofunctor.vsc

import scala.scalajs.js

// import scala.scalajs.js.Thenable.Implicits._

object jsUtils {

  /** js copy all properties from params into the new object without mutating params
    */
  def shallowCopy(source: js.Any): js.Dynamic =
    js.Dynamic.global.Object
      .applyDynamic("assign")(js.Dynamic.literal(), source)
      .asInstanceOf[js.Dynamic]

  /** creates a new js promise
    *
    * you can implicitly convert a `Promise` to a `Future`, and therefore you can directly use the
    * methods of `Future` on `Promise`s with:
    *
    * import scala.scalajs.js.Thenable.Implicits._
    */
  def newJsPromise[T](x: T): js.Promise[T] = {
    js.Promise.resolve(x)
  }

}
