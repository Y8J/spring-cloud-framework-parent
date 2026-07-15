$NACOS_URL = "http://127.0.0.1:8848"
$GROUP = "DEFAULT_GROUP"
$TENANT = "dev"
$TYPE = "yaml"

$scriptDir = if ($PSScriptRoot) { $PSScriptRoot } else { Split-Path $MyInvocation.MyCommand.Path -Parent }
if (-not $scriptDir) { $scriptDir = $PWD.Path }

Write-Host "Connecting to Nacos..." -ForegroundColor Cyan

try {
    $loginBody = "username=nacos&password=nacos"
    $loginResult = Invoke-RestMethod -Uri "$NACOS_URL/nacos/v1/auth/login" `
        -Method Post -Body $loginBody `
        -ContentType "application/x-www-form-urlencoded"
    $accessToken = $loginResult.accessToken
    if (-not $accessToken) {
        Write-Host "ERROR: Failed to get accessToken" -ForegroundColor Red
        exit 1
    }
    Write-Host "Nacos connected OK" -ForegroundColor Green
} catch {
    Write-Host "ERROR: Nacos login failed, please check if Nacos is running" -ForegroundColor Red
    exit 1
}

Write-Host ""

$configFiles = @(
    "common-config.yml",
    "datasource-config.yml",
    "spring-cloud-framework-auth.yml",
    "spring-cloud-framework-gateway.yml",
    "spring-cloud-framework-monitor.yml",
    "spring-cloud-framework-service-user.yml",
    "spring-cloud-framework-service-goods.yml",
    "spring-cloud-framework-service-order.yml",
    "spring-cloud-framework-service-ai.yml",
    "user-related-configuration.yml"
)

$basePath = Join-Path $scriptDir "config\nacos"
$success = 0
$fail = 0

foreach ($dataId in $configFiles) {
    $filePath = Join-Path $basePath $dataId
    if (-not (Test-Path $filePath)) {
        Write-Host "  [FAIL] $dataId - file not found" -ForegroundColor Red
        $fail++
        continue
    }
    $content = Get-Content $filePath -Raw -Encoding UTF8

    try {
        $uri = "$NACOS_URL/nacos/v1/cs/configs"
        $body = "dataId=$dataId&group=$GROUP&tenant=$TENANT&type=$TYPE&accessToken=$accessToken&content=$([Uri]::EscapeDataString($content))"
        Invoke-RestMethod -Uri $uri -Method Post `
            -Body $body -ContentType "application/x-www-form-urlencoded" | Out-Null
        Write-Host "  [OK] $dataId" -ForegroundColor Green
        $success++
    } catch {
        Write-Host "  [FAIL] $dataId - $_" -ForegroundColor Red
        $fail++
    }
}

Write-Host ""
Write-Host "===== Import Complete: OK=$success  FAIL=$fail  TOTAL=$($configFiles.Count) =====" -ForegroundColor Cyan
