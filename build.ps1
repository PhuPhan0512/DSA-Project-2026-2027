param(
    [ValidateSet('build', 'run', 'test', 'benchmark')]
    [string]$Action = 'build'
)

$ErrorActionPreference = 'Stop'
$build = Join-Path $PSScriptRoot 'build'
$classes = Join-Path $build ('classes-' + [Guid]::NewGuid().ToString('N'))
$jar = Join-Path $build 'responsive-text-editor.jar'
$sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src/main/java') -Recurse -Filter '*.java' |
    Select-Object -ExpandProperty FullName)
$jdkBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin' }
$javac = if ($jdkBin) { Join-Path $jdkBin 'javac.exe' } else { 'javac' }
$jarTool = if ($jdkBin) { Join-Path $jdkBin 'jar.exe' } else { 'jar' }
$java = if ($jdkBin) { Join-Path $jdkBin 'java.exe' } else { 'java' }

New-Item -ItemType Directory -Path $classes -Force | Out-Null
try {
    & $javac --release 17 -encoding UTF-8 -d $classes $sources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    & $jarTool --create --file $jar --main-class editor.Main -C $classes .
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    switch ($Action) {
        'run' { & $java -jar $jar }
        'test' { & $java -jar $jar --test }
        'benchmark' { & $java -jar $jar --benchmark (Join-Path $build 'benchmark.csv') }
        'build' { Write-Output "Built $jar" }
    }
    exit $LASTEXITCODE
}
finally {
    foreach ($file in (Get-ChildItem -LiteralPath $classes -Recurse -File)) {
        Remove-Item -LiteralPath $file.FullName
    }
    $folders = Get-ChildItem -LiteralPath $classes -Recurse -Directory |
        Sort-Object { $_.FullName.Length } -Descending
    foreach ($folder in $folders) { Remove-Item -LiteralPath $folder.FullName }
    Remove-Item -LiteralPath $classes
}
