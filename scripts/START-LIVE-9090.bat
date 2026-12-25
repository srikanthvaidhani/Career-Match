@echo off
setlocal
cd /d "%~dp0.."
if not exist "Career-Match.jar" (
  echo Put this launcher in scripts and build the JAR in the project root.
  pause
  exit /b 1
)
echo Career Match V5.4 - Live
echo Open http://localhost:9090/ when Started Career appears. Press Ctrl+C to stop.
echo Use one or both keys. Press Enter to skip a provider.
powershell.exe -NoLogo -NoProfile -Command "$ErrorActionPreference='Stop'; function Read-ProviderKey($label) { $value=Read-Host $label -AsSecureString; try { return ([System.Net.NetworkCredential]::new('',$value)).Password.Trim() } finally { $value.Dispose() } }; try { $env:JSEARCH_API_KEY=Read-ProviderKey 'JSearch API key'; $env:JOOBLE_API_KEY=Read-ProviderKey 'Jooble India API key'; if (!$env:JSEARCH_API_KEY -and !$env:JOOBLE_API_KEY) { Write-Host 'Enter at least one key.'; exit 1 }; java -jar Career-Match.jar --server.port=9090; exit $LASTEXITCODE } finally { $env:JSEARCH_API_KEY=$null; $env:JOOBLE_API_KEY=$null }"
if errorlevel 1 pause
endlocal
