#Requires -Version 7.2
[CmdletBinding()]
param(
    [string]$CsvPath = (Join-Path $PSScriptRoot '../data/map/hanoi/signs.csv'),

    [Parameter(Mandatory)]
    [uri]$ApiBaseUrl,

    [string]$JournalDirectory,

    [switch]$Apply
)

$ErrorActionPreference = 'Stop'
$culture = [Globalization.CultureInfo]::InvariantCulture
if (!$ApiBaseUrl.IsAbsoluteUri -or $ApiBaseUrl.UserInfo -or $ApiBaseUrl.Query -or $ApiBaseUrl.Fragment -or
    $ApiBaseUrl.AbsolutePath.TrimEnd('/') -cne '/api/v1' -or
    ($ApiBaseUrl.Scheme -ne 'https' -and !($ApiBaseUrl.Scheme -eq 'http' -and $ApiBaseUrl.IsLoopback))) {
    throw 'Dùng URL HTTPS kết thúc bằng /api/v1/ hoặc HTTP loopback khi chạy local.'
}

$baseUrl = $ApiBaseUrl.AbsoluteUri.TrimEnd('/')
$csvFile = Get-Item -LiteralPath $CsvPath
$rows = @(Import-Csv -LiteralPath $csvFile.FullName -Encoding utf8)
if ($rows.Count -eq 0) {
    throw 'CSV chưa có biển đã xác minh.'
}

$requiredColumns = 'signTypeCode', 'latitude', 'longitude', 'sourceId', 'evidenceUrl', 'verifiedAt'
foreach ($column in $requiredColumns) {
    if ($column -cnotin $rows[0].PSObject.Properties.Name) {
        throw "CSV thiếu cột $column."
    }
}

$catalog = Invoke-RestMethod -Uri "$baseUrl/sign-types" -TimeoutSec 20 -MaximumRedirection 0
$catalogCodes = @($catalog.items | ForEach-Object { $_.code })
$sourceIds = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
$locations = [Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
$line = 1
$signs = foreach ($row in $rows) {
    $line++
    $code = ([string]$row.signTypeCode).Trim()
    $sourceId = ([string]$row.sourceId).Trim()
    $location = [ordered]@{}
    foreach ($axis in @(@{ Column = 'latitude'; Key = 'lat'; Max = 90 }, @{ Column = 'longitude'; Key = 'lng'; Max = 180 })) {
        $coordinate = 0.0
        if (![double]::TryParse($row.($axis.Column), [Globalization.NumberStyles]::Float, $culture, [ref]$coordinate) -or
            ![double]::IsFinite($coordinate) -or [Math]::Abs($coordinate) -gt $axis.Max) {
            throw "Dòng ${line}: tọa độ $($axis.Column) không hợp lệ."
        }
        $location[$axis.Key] = $coordinate
    }
    if ($code -clike 'other_*' -or $code -cnotin $catalogCodes) {
        throw "Dòng ${line}: mã biển '$code' không có trong danh mục mã cụ thể đang dùng."
    }
    $evidence = $null
    $verifiedAt = [datetime]::MinValue
    if (!$sourceId -or ![uri]::TryCreate($row.evidenceUrl, [UriKind]::Absolute, [ref]$evidence) -or
        $evidence.Scheme -ne 'https' -or
        ![datetime]::TryParseExact($row.verifiedAt, 'yyyy-MM-dd', $culture, [Globalization.DateTimeStyles]::None, [ref]$verifiedAt) -or
        $verifiedAt.Date -gt [datetime]::Today) {
        throw "Dòng ${line}: cần ID nguồn, URL HTTPS đối chiếu và ngày xác minh hợp lệ (yyyy-MM-dd)."
    }
    $payload = @{ signTypeCode = $code; location = $location; headingDeg = $null } | ConvertTo-Json -Compress
    $positionKey = $code + ',' + $location.lat.ToString('R', $culture) + ',' + $location.lng.ToString('R', $culture)
    if (!$sourceIds.Add($sourceId) -or !$locations.Add($positionKey)) {
        throw "Dòng ${line}: trùng ID nguồn hoặc trùng mã biển và tọa độ trong CSV."
    }
    [pscustomobject]@{ SourceId = $sourceId; Code = $code; Location = $location; Payload = $payload }
}

Write-Host "CSV hợp lệ trên ${baseUrl}: $($signs.Count) biển."
if (!$Apply) {
    $signs | Select-Object SourceId, Code, @{n = 'Latitude'; e = { $_.Location.lat }}, @{n = 'Longitude'; e = { $_.Location.lng }}
    return
}

if (!$JournalDirectory) {
    $JournalDirectory = Join-Path $csvFile.DirectoryName '.import-journal'
}
$journalPath = (New-Item -Path $JournalDirectory -ItemType Directory -Force).FullName
foreach ($sign in $signs) {
    $key = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData(
        [Text.Encoding]::UTF8.GetBytes("$baseUrl`n$($sign.SourceId)")
    ))
    $recordPath = Join-Path $journalPath "$key.json"
    if (Test-Path -LiteralPath $recordPath) {
        $record = Get-Content -LiteralPath $recordPath -Raw | ConvertFrom-Json -AsHashtable
        if (!$record.id -or $record.signTypeCode -cne $sign.Code -or
            $record.latitude -ne $sign.Location.lat -or $record.longitude -ne $sign.Location.lng) {
            throw "Cần đối chiếu với backend trước khi nhập tiếp: $recordPath"
        }
        Write-Host "Đã nhập $($sign.SourceId) → $($record.id)."
        continue
    }
    $sign | Add-Member -NotePropertyName RecordPath -NotePropertyValue $recordPath
}

$pending = @($signs | Where-Object { $_.RecordPath })
if ($pending.Count -eq 0) {
    return
}

$credential = Get-Credential -Message 'Tài khoản Signa có quyền thêm biển'
$requestOptions = @{ TimeoutSec = 20; MaximumRedirection = 0 }
$login = @{
    email = $credential.UserName
    password = $credential.GetNetworkCredential().Password
    client = 'WEB'
} | ConvertTo-Json -Compress
try {
    $session = Invoke-RestMethod @requestOptions -Uri "$baseUrl/auth/login" -Method Post -ContentType 'application/json' -Body $login
} finally {
    Remove-Variable login, credential
}

$requestOptions.Headers = @{ Authorization = "Bearer $($session.token)" }
try {
    if ('sign:edit' -cnotin $session.user.permissions) {
        throw 'Tài khoản thiếu quyền sign:edit.'
    }
    foreach ($sign in $pending) {
        $stream = [IO.File]::Open($sign.RecordPath, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
        try {
            $record = [ordered]@{
                apiBaseUrl = $baseUrl; sourceId = $sign.SourceId; signTypeCode = $sign.Code
                latitude = $sign.Location.lat; longitude = $sign.Location.lng; id = $null
            }
            $writer = [IO.StreamWriter]::new($stream)
            try {
                $writer.WriteLine(($record | ConvertTo-Json -Compress))
                $writer.Flush()
                $stream.Flush($true)

                $created = Invoke-RestMethod @requestOptions -Uri "$baseUrl/admin/signs" -Method Post -ContentType 'application/json' -Body $sign.Payload
                if (!$created.id) {
                    throw 'Phản hồi tạo biển thiếu ID.'
                }
                $record.id = $created.id
                $stream.SetLength(0)
                $stream.Position = 0
                $writer.WriteLine(($record | ConvertTo-Json -Compress))
                $writer.Flush()
                $stream.Flush($true)
                Write-Host "Đã nhập $($sign.SourceId) → $($created.id)."
            } finally {
                $writer.Dispose()
            }
        } catch {
            throw "Dừng ở $($sign.SourceId). Đối chiếu backend và nhật ký $($sign.RecordPath) trước khi thử lại. $($_.Exception.Message)"
        } finally {
            $stream.Dispose()
        }
    }
} finally {
    try {
        Invoke-RestMethod @requestOptions -Uri "$baseUrl/auth/logout" -Method Post | Out-Null
    } catch {
        Write-Warning 'Không thu hồi được phiên nhập biển.'
    }
}
