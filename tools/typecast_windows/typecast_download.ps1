# Kabi Lens: Typecast 필재 음성 한 번만 받기 (Python 없이 Windows PowerShell만 사용)
# 키는 이 창에서만 쓰이고 파일에 저장되지 않습니다. 이미 받은 음성은 다시 받지 않습니다(크레딧 0).
$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$todo = Get-Content -Raw -Encoding UTF8 (Join-Path $here 'typecast_todo.json') | ConvertFrom-Json
$out = Join-Path $here 'typecast'
New-Item -ItemType Directory -Force $out | Out-Null
$missing = @($todo | Where-Object { -not (Test-Path (Join-Path $out $_.file)) -or (Get-Item (Join-Path $out $_.file)).Length -lt 1000 })
$chars = ($missing | ForEach-Object { $_.text.Length } | Measure-Object -Sum).Sum
Write-Host ""
Write-Host "전체 $($todo.Count)개 중 받을 음성 $($missing.Count)개 (약 $chars 크레딧)"
if ($missing.Count -gt 0) {
    $sec = Read-Host 'Typecast API 키를 붙여넣고 Enter (마우스 오른쪽 클릭 = 붙여넣기, 화면에는 안 보여요)' -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    $key = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    if (-not $key) { Write-Host '취소했어요.'; exit 1 }
    $key = $key.Trim()
    $n = 0
    foreach ($t in $missing) {
        $body = @{
            voice_id = 'tc_68257f68bc6e3c161ab5078d'; text = $t.text; model = 'ssfm-v30'; language = 'kor'
            prompt = @{ emotion_type = 'preset'; emotion_preset = 'normal'; emotion_intensity = 1.0 }
            output = @{ audio_format = 'mp3'; audio_tempo = 1.0; target_lufs = -16 }
        } | ConvertTo-Json -Depth 4 -Compress
        $file = Join-Path $out $t.file
        try {
            Invoke-WebRequest -Uri 'https://api.typecast.ai/v1/text-to-speech' -Method Post -UseBasicParsing -TimeoutSec 60 `
                -Headers @{ 'X-API-KEY' = $key } -UserAgent 'kabi-lens-tts/0.3 (source=api-page; generated_by=claude)' `
                -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) -OutFile $file
        } catch {
            if (Test-Path $file) { Remove-Item $file }
            Write-Host ""
            Write-Host "[멈춤] $($t.text) : $($_.Exception.Message)"
            Write-Host '받은 것은 그대로 두었어요. 다시 실행하면 나머지만 받아요(재시도로 크레딧을 쓰지 않도록 자동 재시도는 하지 않아요).'
            break
        }
        $n++
        Write-Host ("  {0}/{1}  {2}" -f $n, $missing.Count, $t.text)
        Start-Sleep -Milliseconds 400
    }
    $key = $null
}
$got = @(Get-ChildItem $out -Filter *.mp3 | Where-Object { $_.Length -ge 1000 })
if ($got.Count -gt 0) {
    Compress-Archive -Force -Path $got.FullName -DestinationPath (Join-Path $here 'typecast_voices.zip')
    Write-Host ""
    Write-Host "완료: 음성 $($got.Count)개 -> typecast_voices.zip  (Claude가 노트북에서 바로 가져가요)"
}
