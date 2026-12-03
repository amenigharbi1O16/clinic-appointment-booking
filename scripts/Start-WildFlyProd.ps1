# ============================================================
# MISSION
# ============================================================
# Launches WildFly for production by ensuring CLINIC_DB_PASSWORD is available
# in process environment memory (prompting securely if missing), running
# standalone.bat, and scrubbing any temporary secret from memory on exit.
#
# Collaborates with:
#   - Configure-WildFlyProd.ps1 (configures ClinicDS to read ${env.CLINIC_DB_PASSWORD})
#   - WildFly bin\standalone.bat & standalone\configuration\standalone.xml
# ============================================================

[CmdletBinding()]
param(
    [string]$WildFlyHome = $(if ($env:WILDFLY_HOME) { $env:WILDFLY_HOME } else { 'C:\Users\USER\Downloads\wildfly-42.0.0.Final' }),
    [string]$ServerConfig = 'standalone.xml'
)

# Fail fast and verify WildFly's launcher batch script exists.
$ErrorActionPreference = 'Stop'
$standaloneBatch = Join-Path $WildFlyHome 'bin\standalone.bat'
if (-not (Test-Path -LiteralPath $standaloneBatch -PathType Leaf)) {
    throw "WildFly standalone.bat was not found: $standaloneBatch"
}

$setByScript = $false
$secret = $null
$bstr = [IntPtr]::Zero

try {
    # Prompt interactively only if CLINIC_DB_PASSWORD is not already present in the environment.
    if ([string]::IsNullOrEmpty($env:CLINIC_DB_PASSWORD)) {
        $secret = Read-Host 'Password for the clinic_app PostgreSQL role' -AsSecureString
        if ($secret.Length -eq 0) {
            throw 'The clinic_app password cannot be empty.'
        }
        # Marshal SecureString into process-scoped env var for WildFly child process inheritance.
        $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
        $env:CLINIC_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
        $setByScript = $true
    }
    # Execute WildFly standalone server and capture its process exit code.
    & $standaloneBatch -c $ServerConfig
    $wildFlyExitCode = $LASTEXITCODE
} finally {
    # Clear process env var, unmanaged BSTR buffer, and SecureString regardless of exit path.
    if ($setByScript) {
        $env:CLINIC_DB_PASSWORD = $null
    }
    if ($bstr -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
    if ($null -ne $secret) {
        $secret.Dispose()
    }
}

# Propagate WildFly's non-null exit code back to the calling shell.
if ($null -ne $wildFlyExitCode) {
    exit $wildFlyExitCode
}
