# Teste do adaptador OBD-II (ELM327) no carro: conecta, le quais sensores o carro diz suportar e confere com o que o
# launcher usa. So le; nao grava nada na central (so concede a permissao de localizacao e limpa o logcat).
#
# Uso (PowerShell, com a central no adb e o adaptador ligado na porta OBD do carro, ignicao ligada):
#   powershell -ExecutionPolicy Bypass -File tools\obd-check.ps1
#   powershell -ExecutionPolicy Bypass -File tools\obd-check.ps1 -Device 192.168.1.16:5555 -EsperaSegundos 240
#
# Fluxo: confere que o aparelho e a central, concede a permissao, limpa o log e ESPERA voce abrir a tela OBD Cliente
# (Painel > chave inglesa > CONEXAO, ou Home > chave inglesa na versao nova) e parear/escolher o adaptador. Quando o
# launcher loga "OBD conectado ... PIDs: ...", o script monta o checklist. O texto fica sem acento de proposito
# (o PowerShell 5.1 le arquivo sem BOM como ANSI).
param(
  [string]$Device = '192.168.1.16:5555',
  [int]$EsperaSegundos = 180
)

$ErrorActionPreference = 'Continue'
$ADB = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$PKG = 'com.rocha.jancarlauncher'
$BASE = Join-Path $env:USERPROFILE 'AndroidStudioProjects\jancar-apks\obd-check'
$OUT = Join-Path $BASE (Get-Date -Format 'yyyy-MM-dd_HH-mm')
New-Item -ItemType Directory -Force $OUT | Out-Null

function A { & $ADB -s $Device @args 2>&1 }
function Passo([string]$msg) { Write-Host ""; Write-Host "=== $msg ===" -ForegroundColor Cyan }
function Linha([string]$ok, [string]$txt) {
  $cor = switch ($ok) { 'OK' { 'Green' } 'NAO' { 'Red' } default { 'Yellow' } }
  Write-Host ("  [{0}] {1}" -f $ok, $txt) -ForegroundColor $cor
}

# 1) Aparelho certo (nunca instalar/mexer no celular por engano)
Passo 'Aparelho'
$ErrorActionPreference = 'SilentlyContinue'   # o adb escreve avisos no stderr; o PowerShell 5.1 os trata como erro
& $ADB connect $Device 2>&1 | Out-Null
$lista = (& $ADB devices 2>&1 | Out-String)
if ($lista -notmatch ([regex]::Escape($Device) + '\s+device')) {
  Write-Host "  A central ($Device) nao aparece no adb. Nada foi alterado." -ForegroundColor Red
  Write-Host "  Ligue o ADB sem fio na central, confira o IP (-Device) e rode de novo. Aparelhos vistos:"
  Write-Host $lista
  exit 1
}
$modelo = ((A shell getprop ro.product.model) | Out-String).Trim()
$sdk = ((A shell getprop ro.build.version.sdk) | Out-String).Trim()
Write-Host "  modelo=$modelo  api=$sdk"
if ($modelo -notmatch '8227L') {
  Write-Host "  Isto nao parece a central Jancar 8227L. Nada foi alterado. Confira o IP com -Device." -ForegroundColor Red
  exit 1
}
$versao = ((A shell dumpsys package $PKG) | Select-String 'versionName' | Select-Object -First 1 | Out-String).Trim()
Write-Host "  launcher: $versao"

# 2) Permissao de localizacao (a busca Bluetooth do API 27 exige) e log limpo
Passo 'Preparando'
A shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION | Out-Null
Linha 'OK' 'permissao de localizacao concedida'
A logcat -c | Out-Null
Linha 'OK' 'logcat limpo'

# 3) Espera conectar
Passo 'Conecte o adaptador'
Write-Host "  Na central: abra a tela OBD Cliente, 'Procurar adaptadores', pareie (PIN 1234 ou 0000) e toque no aparelho." -ForegroundColor Yellow
Write-Host "  Esperando ate $EsperaSegundos s pela linha 'OBD conectado'... (Ctrl+C cancela)"
$conectou = $null
$fim = (Get-Date).AddSeconds($EsperaSegundos)
while ((Get-Date) -lt $fim -and -not $conectou) {
  Start-Sleep -Seconds 3
  $log = (A logcat -d -s ObdClient:V) | Out-String
  $conectou = ($log -split "`n") | Where-Object { $_ -match 'OBD conectado em' } | Select-Object -Last 1
}
Start-Sleep -Seconds 5   # deixa o launcher ler alguns ciclos
$logCompleto = (A logcat -d) | Out-String
Set-Content -Path (Join-Path $OUT 'logcat.txt') -Value $logCompleto -Encoding UTF8
A shell screencap -p /sdcard/obd_tela.png | Out-Null
& $ADB -s $Device pull /sdcard/obd_tela.png (Join-Path $OUT 'tela.png') 2>&1 | Out-Null
A shell rm /sdcard/obd_tela.png | Out-Null

# 4) Resultado
Passo 'Resultado'
if (-not $conectou) {
  Linha 'NAO' "nao conectou em $EsperaSegundos s"
  $linhasObd = ($logCompleto -split "`n") | Where-Object { $_ -match 'ObdClient' -and $_ -match 'OBD:' }
  $tentativas = @($linhasObd | Where-Object { $_ -match 'tentando conectar' })
  $falhas = @($linhasObd | Where-Object { $_ -notmatch 'tentando conectar' })
  if ($tentativas.Count -gt 0) {
    Write-Host "  O launcher tentou $($tentativas.Count) vez(es). Ultima: $($tentativas[-1].Trim())"
    if ($falhas.Count -gt 0) { Write-Host "  Motivos das falhas:"; $falhas | Select-Object -Last 4 | ForEach-Object { Write-Host "    $($_.Trim())" } }
    else { Write-Host "  Nenhuma falha registrada ainda: a tentativa pode estar demorando (limite de 15 s por tentativa)." }
  }
  else { Write-Host "  Nenhuma tentativa no log: o launcher nao tentou (Bluetooth desligado, adaptador nao escolhido ou versao sem este log: precisa da 1.13.1)." }
  Write-Host "  Veja tambem a tela da central (Conexao mostra o motivo) e $OUT\tela.png"
  exit 2
}

$pidsTxt = if ($conectou -match 'PIDs:\s*(.*)$') { $Matches[1].Trim() } else { '' }
$nome = if ($conectou -match 'conectado em (.+?);') { $Matches[1] } else { '?' }
$pids = @{}
foreach ($p in ($pidsTxt -split '[,\s]+' | Where-Object { $_ })) { $pids[[Convert]::ToInt32($p, 16)] = $true }
Linha 'OK' "conectado em $nome"
Write-Host "  PIDs que o carro disse suportar ($($pids.Count)): $pidsTxt"

Write-Host ""
Write-Host "  Sensores que o launcher usa:"
function Tem([int]$p) { $pids.ContainsKey($p) }
$linhas = @(
  @('Giro (0C)', (Tem 0x0C)),
  @('Velocidade (0D)', (Tem 0x0D)),
  @('Temperatura da agua (05)', (Tem 0x05)),
  @('Etanol % (52) - opcional, senao usa o botao de combustivel', (Tem 0x52))
)
foreach ($l in $linhas) { Linha ($(if ($l[1]) { 'OK' } else { 'NAO' })) $l[0] }
if (Tem 0x10) { Linha 'OK' 'Consumo: pelo MAF (10)' }
elseif ((Tem 0x0B) -and (Tem 0x0F) -and (Tem 0x0C)) { Linha 'OK' 'Consumo: pelo coletor (0B + 0F + 0C), estimativa' }
else { Linha 'NAO' 'Consumo: indisponivel (sem MAF e sem coletor + temperatura do ar)' }
Linha '??' 'Tensao da bateria: vem do adaptador (ATRV), nao aparece no logcat. Veja na tela OBD Cliente / Painel.'

$caiu = ($logCompleto -split "`n") | Where-Object { $_ -match 'ObdClient' -and $_ -match 'OBD:' } | Select-Object -Last 3
if ($caiu) { Write-Host ""; Write-Host "  Avisos do OBD depois de conectar (pode ser normal ao desligar):"; $caiu | ForEach-Object { Write-Host "    $($_.Trim())" } }

Write-Host ""
Write-Host "  Agora confira com o carro (o OK acima so diz que o sensor existe, nao que o valor esta certo):" -ForegroundColor Yellow
Write-Host "    - giro do Painel = conta-giros do carro; velocidade = velocimetro"
Write-Host "    - ponteiro da agua na tela Fox sobe ao esquentar (so depois de 50 graus)"
Write-Host "    - km/L aparece no Painel andando; tensao ~13,5-14,5 V com o motor ligado"
Write-Host ""
Write-Host "  Arquivos: $OUT (logcat.txt, tela.png)"
