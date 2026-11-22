#Requires -Version 5.1
[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidateSet('Backup', 'Restaurar')]
    [string] $Acao,

    [string] $Arquivo = (Join-Path (Get-Location) 'Sobra-backup.tar')
)

$ErrorActionPreference = 'Stop'
$package = 'br.com.contasalfa'
$adb = (Get-Command adb -CommandType Application | Select-Object -First 1).Source
$archive = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Arquivo)

function Invoke-Adb {
    param([string[]] $CommandArgs)
    & $adb @CommandArgs
    if ($LASTEXITCODE -ne 0) {
        throw 'O ADB falhou. Confira se o aparelho esta conectado, desbloqueado e autorizado.'
    }
}

function Get-ArchiveEntries {
    param([string] $Path)
    $entries = @(& tar -tf $Path)
    if ($LASTEXITCODE -ne 0) { throw 'O arquivo de backup esta incompleto ou invalido.' }
    foreach ($entry in $entries) {
        if ($entry -notmatch '^(databases|files|shared_prefs)(/|$)' -or $entry -match '(^|/)\.\.(/|$)|\\') {
            throw "Caminho inesperado no backup: $entry"
        }
    }
    if ($entries -notcontains 'databases/contas-alfa.db') {
        throw 'O backup nao contem o banco de dados do Sobra.'
    }
    $entries
}

function Copy-Archive {
    param([string] $Path, [switch] $Restore, [string[]] $Folders)

    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $adb
    $start.UseShellExecute = $false
    if ($Restore) {
        $start.Arguments = "shell -T run-as $package tar -xf -"
        $start.RedirectStandardInput = $true
    } else {
        $start.Arguments = "exec-out run-as $package tar -cf - " + ($Folders -join ' ')
        $start.RedirectStandardOutput = $true
    }
    $process = [System.Diagnostics.Process]::Start($start)
    try {
        if ($Restore) {
            $file = [System.IO.File]::OpenRead($Path)
            try { $file.CopyTo($process.StandardInput.BaseStream) }
            finally {
                $file.Dispose()
                $process.StandardInput.Close()
            }
        } else {
            $file = [System.IO.File]::Open($Path, [System.IO.FileMode]::CreateNew)
            try { $process.StandardOutput.BaseStream.CopyTo($file) }
            finally { $file.Dispose() }
        }
        $process.WaitForExit()
        if ($process.ExitCode -ne 0) { throw 'A transferencia do backup pelo ADB foi interrompida.' }
    } finally {
        $process.Dispose()
    }
}

Invoke-Adb @('shell', 'run-as', $package, 'id') | Out-Null
if ($Acao -eq 'Backup') {
    if (Test-Path -LiteralPath $archive) { throw 'Ja existe um backup nesse caminho. Escolha outro nome.' }
    $pending = $archive + '.parcial'
    if (Test-Path -LiteralPath $pending) { throw 'Ja existe uma tentativa anterior nesse caminho. Escolha outro nome.' }
    Invoke-Adb @('shell', 'am', 'force-stop', $package)
    $existing = Invoke-Adb @('shell', 'run-as', $package, 'ls', '-1')
    $folders = @($existing | Where-Object { $_ -in @('databases', 'files', 'shared_prefs') })
    if ($folders -notcontains 'databases') { throw 'Nenhum banco do Sobra encontrado no aparelho.' }
    Copy-Archive -Path $pending -Folders $folders
    $null = Get-ArchiveEntries $pending
    Move-Item -LiteralPath $pending -Destination $archive
    Write-Output "Backup verificado: $archive"
} else {
    $null = Get-ArchiveEntries $archive
    Invoke-Adb @('shell', 'am', 'force-stop', $package)
    $existing = Invoke-Adb @('shell', 'run-as', $package, 'ls', '-1')
    if ($existing -contains 'databases') {
        $databases = Invoke-Adb @('shell', 'run-as', $package, 'ls', '-1', 'databases')
        if ($databases -contains 'contas-alfa.db') {
            throw 'Ja existe um banco no aparelho. Restaure somente numa instalacao nova, antes de abrir o app.'
        }
    }
    Copy-Archive -Path $archive -Restore
    Invoke-Adb @('shell', 'run-as', $package, 'ls', 'databases/contas-alfa.db') | Out-Null
    Write-Output 'Backup restaurado. Agora voce pode abrir o Sobra.'
}
