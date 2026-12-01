[CmdletBinding()]
param(
    [string]$WildFlyHome = $(if ($env:WILDFLY_HOME) { $env:WILDFLY_HOME } else { 'C:\Users\USER\Downloads\wildfly-42.0.0.Final' }),
    [string]$DatabaseHost = '127.0.0.1',
    [int]$DatabasePort = 5432,
    [string]$DatabaseName = 'clinic_booking',
    [string]$DatabaseUser = 'clinic_app'
)

$ErrorActionPreference = 'Stop'

$standaloneConfig = Join-Path $WildFlyHome 'standalone\configuration\standalone.xml'
$mavenDriver = Join-Path $env:USERPROFILE '.m2\repository\org\postgresql\postgresql\42.7.14\postgresql-42.7.14.jar'
$expectedUrl = "jdbc:postgresql://${DatabaseHost}:${DatabasePort}/${DatabaseName}"

# Accept either WildFly's base layer module path or a custom modules\org\postgresql\main layout.
$customModuleDir = Join-Path $WildFlyHome 'modules\org\postgresql\main'
$baseModuleDir = Join-Path $WildFlyHome 'modules\system\layers\base\org\postgresql\main'
$moduleDirectory = if (Test-Path -LiteralPath (Join-Path $customModuleDir 'module.xml') -PathType Leaf) {
    $customModuleDir
} else {
    $baseModuleDir
}
$moduleDescriptor = Join-Path $moduleDirectory 'module.xml'
$moduleJar = Join-Path $moduleDirectory 'postgresql-42.7.14.jar'

if (-not (Test-Path -LiteralPath $standaloneConfig -PathType Leaf)) {
    throw "WildFly configuration was not found: $standaloneConfig"
}
if (-not (Test-Path -LiteralPath $mavenDriver -PathType Leaf)) {
    throw "PostgreSQL 42.7.14 driver was not found in the Maven cache: $mavenDriver"
}

$moduleXml = @'
<?xml version="1.0" encoding="UTF-8"?>
<module xmlns="urn:jboss:module:1.9" name="org.postgresql">
    <resources>
        <resource-root path="postgresql-42.7.14.jar"/>
    </resources>
    <dependencies>
        <module name="java.logging"/>
        <module name="java.naming"/>
        <module name="java.security.jgss"/>
        <module name="java.sql"/>
        <module name="java.xml"/>
    </dependencies>
</module>
'@

$document = [System.Xml.XmlDocument]::new()
$document.PreserveWhitespace = $true
$document.Load($standaloneConfig)
$dataSourcesNodes = $document.SelectNodes("//*[local-name()='subsystem' and starts-with(namespace-uri(), 'urn:jboss:domain:datasources:')]/*[local-name()='datasources']")
if ($dataSourcesNodes.Count -ne 1) {
    throw "Expected one WildFly datasources subsystem; found $($dataSourcesNodes.Count)."
}
$dataSources = $dataSourcesNodes[0]
$dataSourcesNamespace = $dataSources.NamespaceURI
$drivers = $dataSources.SelectSingleNode("./*[local-name()='drivers']")
if ($null -eq $drivers) {
    throw 'The WildFly datasources subsystem has no drivers element.'
}

$existingDriver = $drivers.SelectSingleNode("./*[local-name()='driver' and @name='postgresql']")
if ($null -ne $existingDriver -and $existingDriver.GetAttribute('module') -ne 'org.postgresql') {
    throw 'A different postgresql driver registration already exists; it was left unchanged.'
}
$existingDataSource = $dataSources.SelectSingleNode("./*[local-name()='datasource' and @jndi-name='java:/jboss/datasources/ClinicDS']")
if ($null -ne $existingDataSource) {
    $existingUrl = $existingDataSource.SelectSingleNode("./*[local-name()='connection-url']")
    $existingDriverName = $existingDataSource.SelectSingleNode("./*[local-name()='driver']")
    $securityElement = $existingDataSource.SelectSingleNode("./*[local-name()='security']")
    $existingUserNode = $existingDataSource.SelectSingleNode("./*[local-name()='security']/*[local-name()='user-name']")
    $existingPasswordNode = $existingDataSource.SelectSingleNode("./*[local-name()='security']/*[local-name()='password']")
    $actualUrl = if ($null -ne $existingUrl) { $existingUrl.InnerText.Trim() } else { '' }
    $actualDriver = if ($null -ne $existingDriverName) { $existingDriverName.InnerText.Trim() } else { '' }
    $actualUser = if ($null -ne $existingUserNode) {
        $existingUserNode.InnerText.Trim()
    } elseif ($null -ne $securityElement -and $securityElement.HasAttribute('user-name')) {
        $securityElement.GetAttribute('user-name').Trim()
    } else { '' }
    $actualPassword = if ($null -ne $existingPasswordNode) {
        $existingPasswordNode.InnerText.Trim()
    } elseif ($null -ne $securityElement -and $securityElement.HasAttribute('password')) {
        $securityElement.GetAttribute('password').Trim()
    } else { '' }
    if ($actualUrl -ne $expectedUrl -or
        $actualDriver -ne 'postgresql' -or
        $actualUser -ne $DatabaseUser -or
        $actualPassword -ne '${env.CLINIC_DB_PASSWORD}') {
        throw "An existing ClinicDS configuration differs from expected ($expectedUrl, user=$DatabaseUser); it was left unchanged."
    }
}

if (Test-Path -LiteralPath $moduleDescriptor -PathType Leaf) {
    $installedModuleXml = [xml](Get-Content -LiteralPath $moduleDescriptor -Raw)
    if ($installedModuleXml.module.name -ne 'org.postgresql') {
        throw "An existing module descriptor does not define org.postgresql: $moduleDescriptor"
    }
}
if (Test-Path -LiteralPath $moduleJar -PathType Leaf) {
    $sourceHash = (Get-FileHash -LiteralPath $mavenDriver -Algorithm SHA256).Hash
    $installedHash = (Get-FileHash -LiteralPath $moduleJar -Algorithm SHA256).Hash
    if ($sourceHash -ne $installedHash) {
        throw "An existing PostgreSQL module JAR differs from the Maven 42.7.14 driver: $moduleJar"
    }
}

New-Item -ItemType Directory -Path $moduleDirectory -Force | Out-Null
if (-not (Test-Path -LiteralPath $moduleJar -PathType Leaf)) {
    Copy-Item -LiteralPath $mavenDriver -Destination $moduleJar
}
if (-not (Test-Path -LiteralPath $moduleDescriptor -PathType Leaf)) {
    Set-Content -LiteralPath $moduleDescriptor -Value $moduleXml -Encoding UTF8
}

$configurationChanged = $false
if ($null -eq $existingDriver) {
    $driverNode = $document.CreateElement('driver', $dataSourcesNamespace)
    $driverNode.SetAttribute('name', 'postgresql')
    $driverNode.SetAttribute('module', 'org.postgresql')
    $classNode = $document.CreateElement('driver-class', $dataSourcesNamespace)
    $classNode.InnerText = 'org.postgresql.Driver'
    $driverNode.AppendChild($document.CreateWhitespace("`n                        ")) | Out-Null
    $driverNode.AppendChild($classNode) | Out-Null
    $driverNode.AppendChild($document.CreateWhitespace("`n                    ")) | Out-Null
    $closingIndent = $drivers.LastChild
    if ($closingIndent.NodeType -eq [System.Xml.XmlNodeType]::Whitespace) {
        $drivers.InsertBefore($document.CreateWhitespace("`n                    "), $closingIndent) | Out-Null
        $drivers.InsertBefore($driverNode, $closingIndent) | Out-Null
    } else {
        $drivers.AppendChild($document.CreateWhitespace("`n                    ")) | Out-Null
        $drivers.AppendChild($driverNode) | Out-Null
        $drivers.AppendChild($document.CreateWhitespace("`n                ")) | Out-Null
    }
    $configurationChanged = $true
}

if ($null -eq $existingDataSource) {
    $dataSourceNode = $document.CreateElement('datasource', $dataSourcesNamespace)
    $dataSourceNode.SetAttribute('jndi-name', 'java:/jboss/datasources/ClinicDS')
    $dataSourceNode.SetAttribute('pool-name', 'ClinicDS')
    $dataSourceNode.SetAttribute('enabled', 'true')
    $dataSourceNode.SetAttribute('use-java-context', 'true')

    $urlNode = $document.CreateElement('connection-url', $dataSourcesNamespace)
    $urlNode.InnerText = $expectedUrl
    $driverNode = $document.CreateElement('driver', $dataSourcesNamespace)
    $driverNode.InnerText = 'postgresql'
    $securityNode = $document.CreateElement('security', $dataSourcesNamespace)
    $usernameNode = $document.CreateElement('user-name', $dataSourcesNamespace)
    $usernameNode.InnerText = $DatabaseUser
    $passwordNode = $document.CreateElement('password', $dataSourcesNamespace)
    $passwordNode.InnerText = '${env.CLINIC_DB_PASSWORD}'

    $securityNode.AppendChild($document.CreateWhitespace("`n                        ")) | Out-Null
    $securityNode.AppendChild($usernameNode) | Out-Null
    $securityNode.AppendChild($document.CreateWhitespace("`n                        ")) | Out-Null
    $securityNode.AppendChild($passwordNode) | Out-Null
    $securityNode.AppendChild($document.CreateWhitespace("`n                    ")) | Out-Null

    foreach ($child in @($urlNode, $driverNode, $securityNode)) {
        $dataSourceNode.AppendChild($document.CreateWhitespace("`n                    ")) | Out-Null
        $dataSourceNode.AppendChild($child) | Out-Null
    }
    $dataSourceNode.AppendChild($document.CreateWhitespace("`n                ")) | Out-Null

    $driverIndent = $drivers.PreviousSibling
    if ($null -eq $driverIndent -or $driverIndent.NodeType -ne [System.Xml.XmlNodeType]::Whitespace) {
        $driverIndent = $drivers
    }
    $dataSources.InsertBefore($document.CreateWhitespace("`n                "), $driverIndent) | Out-Null
    $dataSources.InsertBefore($dataSourceNode, $driverIndent) | Out-Null
    $configurationChanged = $true
}

if ($configurationChanged) {
    $timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $backupPath = "$standaloneConfig.backup-$timestamp.bak"
    $temporaryPath = "$standaloneConfig.tmp"
    Copy-Item -LiteralPath $standaloneConfig -Destination $backupPath
    try {
        $document.Save($temporaryPath)
        Move-Item -LiteralPath $temporaryPath -Destination $standaloneConfig -Force
    } finally {
        if (Test-Path -LiteralPath $temporaryPath) {
            Remove-Item -LiteralPath $temporaryPath -Force
        }
    }
    Write-Output "Updated WildFly configuration (backup: $backupPath)."
} else {
    Write-Output 'WildFly datasource and driver configuration already match; no XML changes made.'
}

Write-Output "PostgreSQL 42.7.14 module is ready at $moduleDirectory."
Write-Output 'ClinicDS uses ${env.CLINIC_DB_PASSWORD}; no database password was written to disk.'
