param(
    [switch] $Online,
    [string] $Java25 = "",
    [string] $KotlinLib = "",
    [string] $LibraryDir = ".tools/jvm"
)

$ErrorActionPreference = "Stop"
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    if (!$Java25) {
        $jdk = Get-ChildItem .tools -Directory -Filter "jdk-25*" | Select-Object -First 1
        $Java25 = Join-Path $jdk.FullName "bin/java.exe"
    }
    if (!$KotlinLib) {
        $compiler = (Get-Command kotlinc).Source
        $KotlinLib = Join-Path (Split-Path (Split-Path $compiler)) "lib"
    }
    $source = "app/src/main/kotlin/vn/group25/dinhtrithuc"
    $output = ".tools/smoke.jar"
    $argfile = ".tools/smoke.args"
    @("-cp", "`"$LibraryDir/litert.jar;$LibraryDir/gson.jar`"", "$source/Game.kt", "$source/Prompts.kt",
      "$source/QuizAI.kt", "$source/Research.kt", "$source/Calls.kt", "tools/ModelSmoke.kt", "-d", $output) |
        Set-Content -Encoding Ascii $argfile
    kotlinc "@$argfile"
    if ($LASTEXITCODE -ne 0) { throw "Kotlin compilation failed" }
    $cp = "$output;$LibraryDir/*;$KotlinLib/kotlin-stdlib.jar;$KotlinLib/kotlin-reflect.jar"
    & $Java25 "--enable-native-access=ALL-UNNAMED" "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" -cp $cp ModelSmokeKt "$Online"
    if ($LASTEXITCODE -ne 0) { throw "Model test failed" }
} finally {
    Pop-Location
}
