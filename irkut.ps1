$ErrorActionPreference = "Stop"
$Utf8 = [System.Text.UTF8Encoding]::new($false)
$OutputEncoding = $Utf8
try { [Console]::OutputEncoding = $Utf8 } catch { }
try { [Console]::InputEncoding = $Utf8 } catch { }
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$Jar = Join-Path $Root "dist/irkut-compiler.jar"
if (-not (Test-Path $Jar)) {
    if (-not (Test-Path (Join-Path $Root "scripts/Build.java"))) { throw "Missing dist/irkut-compiler.jar" }
    & java "-Dfile.encoding=UTF-8" (Join-Path $Root "scripts/Build.java") $Root
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
& java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -jar $Jar @args
exit $LASTEXITCODE
