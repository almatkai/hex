$ErrorActionPreference = 'Stop'

$payload = hex remote pair | ConvertFrom-Json
if ($LASTEXITCODE -ne 0 -or $payload.type -ne 'hex-remote-pair' -or $payload.version -ne 1) {
    throw 'Enable Remote dictation in Hex and connect Tailscale before pairing.'
}
$endpoint = [Uri]$payload.url
if ($endpoint.Scheme -ne 'http' -or $endpoint.Authority -notmatch '^100\.(?:6[4-9]|[78][0-9]|9[0-9]|1[01][0-9]|12[0-7])\.\d{1,3}\.\d{1,3}:\d+$' -or
    $payload.code -notmatch '^[A-Za-z0-9_-]{16,128}$') {
    throw 'Hex returned an invalid pairing payload.'
}
Set-Clipboard -Value "hex-remote://pair/$($endpoint.Authority)/$($payload.code)"
Write-Output 'Pairing link copied. It expires in five minutes.'
