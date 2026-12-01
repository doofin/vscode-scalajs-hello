import scala.sys.process.*
import org.scalajs.linker.interface.{ModuleKind, ModuleInitializer, ModuleSplitStyle}

val mScalaVersion = "3.3.9"
val extOutdir = "out" // output directory for the extension
val vscNpmDependencies = Seq(
  "@types/vscode" -> "1.96.0",
  "@types/node" -> "16.11.7",
  "@types/node-fetch" -> "2.5.12",
  "@vscode/prompt-tsx" -> "0.3.0-alpha.18",
  "vscode-languageclient" -> "9.0.1"
)
// open command in sbt
lazy val launchVSCode = taskKey[Unit]("launch VS Code")
lazy val prepareExtension = taskKey[Unit]("prepare extension output")

addCommandAlias("compile", ";vscodeExtension/fastOptJS")
addCommandAlias("dev", "~vscodeExtension/fastOptJS")
addCommandAlias("fix", ";scalafixEnable;scalafixAll;")
addCommandAlias("p", "publishLocal")
addCommandAlias("open", ";vscodeExtension/fastOptJS;prepareExtension;launchVSCode")

// the library project
lazy val root: Project = project
  .in(file("."))
  .enablePlugins(
    ScalaJSPlugin,
    ScalaJSBundlerPlugin,
    ScalablyTypedConverterPlugin
  )
  .settings(
    moduleName := "vsc",
    organization := "com.ecofunctor",
    scalaVersion := mScalaVersion,
    // warn unused imports and vars
    scalacOptions ++= Seq(
      "-Wunused:all"
    ),
    // check if it is running in test
    // testOptions += Tests.Setup(_ => sys.props("testing") = "true"),
    libraryDependencies += "org.scalameta" %%% "munit" % "1.0.4" % Test,
    Compile / npmDependencies ++= vscNpmDependencies,
    /* ++ // check if it is running in test
        (if (sys.props.get("testing") != Some("true"))
           Seq(
             "@types/vscode" -> "1.96.0"
           )
         else Seq.empty), */
    // don't generate types with scalablytyped
    stIgnore ++= List(),
    prepareExtension := prepareExtensionTask().value,
    launchVSCode := openVSCodeTask().value
  )

// the demo extension project, so main entry doesn't clash when use it as a library
lazy val vscodeExtension = project
  .in(file("vscodeExtension"))
  .enablePlugins(ScalaJSPlugin, ScalaJSBundlerPlugin)
  .dependsOn(root)
  .settings(
    moduleName := "vsc-demo",
    organization := "com.ecofunctor",
    scalaVersion := mScalaVersion,
    Compile / scalaSource := baseDirectory.value.getParentFile / "src" / "extension",
    // Compile / npmDependencies ++= vscNpmDependencies,
    Compile / fastOptJS / artifactPath :=
      baseDirectory.value.getParentFile / extOutdir / "extension.js",
    Compile / fullOptJS / artifactPath :=
      baseDirectory.value.getParentFile / extOutdir / "extension.js"
  )

lazy val integrationTest = project
  .in(file("integrationTest"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(root)
  .settings(
    moduleName := "vsc-integration-test",
    scalaVersion := mScalaVersion,
    Compile / sourceDirectory := baseDirectory.value.getParentFile / "src" / "inteTest",
    Compile / mainClass := Some("com.ecofunctor.vsc.IntegrationTestMain"),
    scalaJSUseMainModuleInitializer := true,
    scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.CommonJSModule)),
    Compile / fastOptJS / artifactPath :=
      baseDirectory.value.getParentFile / extOutdir / "test" / "extension.test.js",
    libraryDependencies += "org.scalameta" %%% "munit" % "1.0.4"
  )

def openVSCodeTask(openVscode: Boolean = true): Def.Initialize[Task[Unit]] =
  Def
    .task[Unit] {
      val base = (ThisProject / baseDirectory).value
      val log = (ThisProject / streams).value.log

      val path = base.getCanonicalPath
      // launch vscode
      if (openVscode) {
        mLog("[opening] vscode")
        s"code --extensionDevelopmentPath=$path" ! log
      }
      ()
    }

def mLog(message: String): Unit = println(s"\u001b[33m[log] ${message}\u001b[0m")

def prepareExtensionTask(): Def.Initialize[Task[Unit]] =
  Def.task[Unit] {
    val base = (ThisProject / baseDirectory).value
    val log = (ThisProject / streams).value.log
    val output = base / extOutdir

    IO.createDirectory(output / "server")
    IO.createDirectory(output / "test")
    IO.copyFile(base / "package.json", output / "package.json")
    IO.copyFile(base / "src" / "res" / "server.js", output / "server" / "server.js")
    mLog(s"Copied server.js to output directory: ${output.getAbsolutePath}")

    def run(command: Seq[String]): Unit = {
      val exitCode = Process(command, base).!(log)
      if (exitCode != 0) sys.error(s"Command failed ($exitCode): ${command.mkString(" ")}")
    }

    run(Seq("npm", "pkg", "set", "main=./extension", "--prefix", output.getAbsolutePath))
    run(
      Seq(
        "npm",
        "install",
        "--prefix",
        output.getAbsolutePath,
        "--no-audit",
        "--no-fund"
      )
    )
  }
/* lazy val installDependencies = Def.task[Unit] {
  val base = (ThisProject / baseDirectory).value
  val log = (ThisProject / streams).value.log
  if (!(base / "node_module").exists) {
    val pb =
      new java.lang.ProcessBuilder("npm", "install")
        .directory(base)
        .redirectErrorStream(true)

    pb ! log
  }
} */
