[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('PrepareInstall', 'Install', 'Uninstall')]
    [string] $Action,

    [Parameter(Mandatory = $true)]
    [string] $InstallDir
)

$ErrorActionPreference = 'Stop'

$InstallDir = [System.IO.Path]::GetFullPath($InstallDir)

$sensorServiceName = 'ControlPcSensorService'
$sensorServiceDisplayName = 'Control PC - Servicio de sensores'
$sensorServiceDescription = 'Lee los sensores del PC y los expone por un pipe local para Control PC.'
$helperServiceName = 'ControlPcCleanupHelper'
$helperServiceDisplayName = 'Control PC - Ayudante de limpieza'
$helperServiceDescription = 'Ayudante elevado para limpiar solo los temporales de Windows.'
$agentProcessName = 'ControlPc.DesktopAgent'
$sensorProcessName = 'ControlPc.SensorService'
$helperProcessName = 'ControlPc.CleanupHelper'
$agentExecutable = Join-Path $InstallDir 'Agent\ControlPc.DesktopAgent.exe'
$sensorExecutable = Join-Path $InstallDir 'SensorService\ControlPc.SensorService.exe'
$helperExecutable = Join-Path $InstallDir 'CleanupHelper\ControlPc.CleanupHelper.exe'
$firewallRules = @(
    @{
        DisplayName = 'Control PC - API local'
        Description = 'API HTTPS local de Control PC, solo en red privada y subred local.'
        Protocol = 'TCP'
        LocalPort = 54444
    },
    @{
        DisplayName = 'Control PC - mDNS'
        Description = 'Descubrimiento mDNS local de Control PC, solo en red privada y subred local.'
        Protocol = 'UDP'
        LocalPort = 5353
    }
)

function Assert-Administrator {
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent()
    $principal = New-Object Security.Principal.WindowsPrincipal($identity)
    if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        throw 'Las acciones del instalador requieren permisos de administrador.'
    }
}

function Assert-FirewallPrerequisites {
    if (-not (Get-Command New-NetFirewallRule -ErrorAction SilentlyContinue)) {
        throw 'No está disponible el módulo de firewall de Windows (New-NetFirewallRule).'
    }

    $firewall = Get-Service -Name MpsSvc -ErrorAction SilentlyContinue
    if ($null -eq $firewall) {
        throw 'No se encontró el servicio Firewall de Windows (MpsSvc).'
    }

    try {
        if ($firewall.Status -ne 'Running') {
            throw 'El servicio Firewall de Windows (MpsSvc) debe estar en ejecución.'
        }
    } finally {
        $firewall.Dispose()
    }
}

function Assert-NoAgentRunning {
    $processes = @(Get-Process -Name $agentProcessName -ErrorAction SilentlyContinue)
    if ($processes.Count -gt 0) {
        throw 'Control PC está abierto. Ciérralo desde el icono de la bandeja del sistema y vuelve a ejecutar el instalador.'
    }
}

function Assert-NoComponentProcesses {
    $processes = @(
        Get-Process -Name @($sensorProcessName, $helperProcessName) -ErrorAction SilentlyContinue
    )
    if ($processes.Count -gt 0) {
        $detail =
            ($processes |
                Sort-Object ProcessName, Id |
                ForEach-Object { "$($_.ProcessName) (PID $($_.Id))" }) -join ', '
        throw "Hay procesos de Control PC en ejecución: $detail. Ciérralos y vuelve a ejecutar el instalador."
    }
}

function Assert-RequiredFiles {
    foreach ($path in @($agentExecutable, $sensorExecutable, $helperExecutable)) {
        if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
            throw "No se encontró el archivo necesario: $path"
        }
    }
}

function Test-ControlPcServiceExists {
    param([string] $Name)

    $service = Get-Service -Name $Name -ErrorAction SilentlyContinue
    if ($null -eq $service) {
        return $false
    }

    $service.Dispose()
    return $true
}

function Stop-ControlPcService {
    param([string] $Name)

    $service = Get-Service -Name $Name -ErrorAction SilentlyContinue
    if ($null -eq $service) {
        return
    }

    try {
        if ($service.Status -ne [System.ServiceProcess.ServiceControllerStatus]::Stopped) {
            if ($service.Status -ne [System.ServiceProcess.ServiceControllerStatus]::StopPending) {
                $service.Stop()
            }

            $service.WaitForStatus(
                [System.ServiceProcess.ServiceControllerStatus]::Stopped,
                [TimeSpan]::FromSeconds(30)
            )
        }
    } catch {
        throw "No se pudo detener el servicio ${Name}: $($_.Exception.Message)"
    } finally {
        $service.Dispose()
    }
}

function Remove-ControlPcService {
    param([string] $Name)

    if (-not (Test-ControlPcServiceExists -Name $Name)) {
        return
    }

    Stop-ControlPcService -Name $Name

    & sc.exe delete $Name | Out-Null
    if ($LASTEXITCODE -ne 0 -and $LASTEXITCODE -ne 1060) {
        throw "No se pudo eliminar el servicio ${Name} (código $LASTEXITCODE)."
    }

    $deadline = [DateTime]::UtcNow.AddSeconds(15)
    while (Test-ControlPcServiceExists -Name $Name) {
        if ([DateTime]::UtcNow -ge $deadline) {
            throw "El servicio ${Name} sigue registrado después de pedir su eliminación."
        }

        Start-Sleep -Milliseconds 250
    }
}

function New-ControlPcService {
    param(
        [string] $Name,
        [string] $DisplayName,
        [string] $Description,
        [string] $BinaryPath
    )

    $quotedBinaryPath = '"' + $BinaryPath + '"'
    New-Service `
        -Name $Name `
        -BinaryPathName $quotedBinaryPath `
        -DisplayName $DisplayName `
        -Description $Description `
        -StartupType Automatic `
        -ErrorAction Stop |
        Out-Null
}

function Start-ControlPcService {
    param([string] $Name)

    try {
        Start-Service -Name $Name -ErrorAction Stop
    } catch {
        throw "No se pudo iniciar el servicio ${Name}: $($_.Exception.Message)"
    }

    $service = Get-Service -Name $Name -ErrorAction Stop
    try {
        $service.WaitForStatus(
            [System.ServiceProcess.ServiceControllerStatus]::Running,
            [TimeSpan]::FromSeconds(30)
        )
    } catch {
        throw "No se pudo iniciar el servicio ${Name}: $($_.Exception.Message)"
    } finally {
        $service.Dispose()
    }
}

function Remove-ControlPcFirewallRules {
    foreach ($rule in $firewallRules) {
        $existing = @(Get-NetFirewallRule -DisplayName $rule.DisplayName -ErrorAction SilentlyContinue)
        if ($existing.Count -gt 0) {
            $existing | Remove-NetFirewallRule -ErrorAction Stop
        }
    }
}

function Add-ControlPcFirewallRules {
    Remove-ControlPcFirewallRules

    foreach ($rule in $firewallRules) {
        New-NetFirewallRule `
            -DisplayName $rule.DisplayName `
            -Description $rule.Description `
            -Direction Inbound `
            -Action Allow `
            -Enabled True `
            -Profile Private `
            -Program $agentExecutable `
            -Protocol $rule.Protocol `
            -LocalPort $rule.LocalPort `
            -RemoteAddress LocalSubnet `
            -ErrorAction Stop |
            Out-Null
    }
}

function Invoke-PrepareInstall {
    Write-Output 'Comprobando procesos y servicios existentes de Control PC...'
    Assert-FirewallPrerequisites
    Assert-NoAgentRunning

    if (-not (Test-ControlPcServiceExists -Name $sensorServiceName)) {
        $sensorProcesses = @(Get-Process -Name $sensorProcessName -ErrorAction SilentlyContinue)
        if ($sensorProcesses.Count -gt 0) {
            throw 'Hay una copia manual del servicio de sensores en ejecución. Ciérrala y vuelve a ejecutar el instalador.'
        }
    }

    if (-not (Test-ControlPcServiceExists -Name $helperServiceName)) {
        $helperProcesses = @(Get-Process -Name $helperProcessName -ErrorAction SilentlyContinue)
        if ($helperProcesses.Count -gt 0) {
            throw 'Hay una copia manual del ayudante de limpieza en ejecución. Ciérrala y vuelve a ejecutar el instalador.'
        }
    }

    Remove-ControlPcService -Name $sensorServiceName
    Remove-ControlPcService -Name $helperServiceName
    Assert-NoComponentProcesses
}

function Invoke-Install {
    Write-Output 'Configurando los servicios y las reglas de firewall de Control PC...'
    Assert-FirewallPrerequisites
    Assert-RequiredFiles
    Assert-NoAgentRunning
    Assert-NoComponentProcesses

    if ((Test-ControlPcServiceExists -Name $sensorServiceName) -or
        (Test-ControlPcServiceExists -Name $helperServiceName)) {
        throw 'Los servicios de Control PC ya existen. Vuelve a ejecutar el instalador completo.'
    }

    $createdServices = @()
    try {
        New-ControlPcService `
            -Name $sensorServiceName `
            -DisplayName $sensorServiceDisplayName `
            -Description $sensorServiceDescription `
            -BinaryPath $sensorExecutable
        $createdServices += $sensorServiceName

        New-ControlPcService `
            -Name $helperServiceName `
            -DisplayName $helperServiceDisplayName `
            -Description $helperServiceDescription `
            -BinaryPath $helperExecutable
        $createdServices += $helperServiceName

        Add-ControlPcFirewallRules
        Start-ControlPcService -Name $sensorServiceName
        Start-ControlPcService -Name $helperServiceName
    } catch {
        $failure = $_.Exception.Message
        foreach ($serviceName in $createdServices) {
            try {
                Remove-ControlPcService -Name $serviceName
            } catch {
                Write-Output "No se pudo revertir el servicio ${serviceName}: $($_.Exception.Message)"
            }
        }

        try {
            Remove-ControlPcFirewallRules
        } catch {
            Write-Output "No se pudieron revertir las reglas de firewall: $($_.Exception.Message)"
        }

        throw $failure
    }
}

function Invoke-Uninstall {
    Write-Output 'Retirando los servicios y las reglas de firewall de Control PC...'
    Assert-NoAgentRunning
    Remove-ControlPcService -Name $sensorServiceName
    Remove-ControlPcService -Name $helperServiceName
    Remove-ControlPcFirewallRules
}

try {
    Assert-Administrator
    switch ($Action) {
        'PrepareInstall' {
            Invoke-PrepareInstall
        }
        'Install' {
            Invoke-Install
        }
        'Uninstall' {
            Invoke-Uninstall
        }
    }

    exit 0
} catch {
    [Console]::Error.WriteLine("Control PC: $($_.Exception.Message)")
    exit 1
}
