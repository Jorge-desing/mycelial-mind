$ErrorActionPreference = "Stop"

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
Push-Location $repoRoot
try {
    uv sync --locked
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $jobs = foreach ($studio in "model", "texture", "particle") {
        Start-Job -ArgumentList $repoRoot, $studio -ScriptBlock {
            param($root, $name)
            $ErrorActionPreference = "Continue"
            Set-Location $root
            $studioDir = "scripts/${name}_studio"
            $output = [System.Collections.Generic.List[string]]::new()

            $testOut = & uv run --locked --no-sync python -m unittest discover -s "$studioDir/tests" -v 2>&1
            foreach ($line in $testOut) { $output.Add([string]$line) }
            $code = $LASTEXITCODE

            if ($code -eq 0) {
                $checkArgs = @("--check")
                if ($name -eq "texture") { $checkArgs += "--pbr" }
                $buildOut = & uv run --locked --no-sync python "$studioDir/build_${name}s.py" @checkArgs 2>&1
                foreach ($line in $buildOut) { $output.Add([string]$line) }
                $code = $LASTEXITCODE
            }

            [pscustomobject]@{
                Studio   = $name
                ExitCode = $code
                Lines    = $output.ToArray()
            }
        }
    }

    $null = $jobs | Wait-Job
    $failed = $false
    foreach ($job in $jobs) {
        $result = $job | Receive-Job
        $studioName = if ($result -and $result.Studio) { $result.Studio } else { "unknown" }
        Write-Output "=== ${studioName}_studio ==="
        if ($result -and $result.Lines) {
            $result.Lines | ForEach-Object { Write-Output $_ }
        }
        if ($job.State -ne "Completed" -or -not $result -or $result.ExitCode -ne 0) {
            Write-Error "Studio '$studioName' verification failed (state=$($job.State), exit=$(if ($result) { $result.ExitCode } else { 'null' }))"
            $failed = $true
        }
    }
    $jobs | Remove-Job -Force
    if ($failed) { exit 1 }
} finally {
    Pop-Location
}
