# ヲタ的聲音: Windows 內建日文語音（Haruka）念台詞 → voice/*.wav
# 之後用 ffmpeg 降低音高（asetrate 0.70 / 0.80 + atempo 補回速度）轉成 assets/wotagei/sounds/wota/<名字>_a/_b.ogg
Add-Type -AssemblyName System.Speech
$s = New-Object System.Speech.Synthesis.SpeechSynthesizer
$s.SelectVoice("Microsoft Haruka Desktop")
$lines = [ordered]@{
 "call_hai"="ハイッ！"; "call_haihai"="ハイ！ハイ！"; "call_oi"="オイッ！"; "call_fuffu"="フッフー！";
 "call_tiger"="タイガー！"; "call_fire"="ファイヤー！"; "call_cyber"="サイバー！"; "call_fiber"="ファイバー！";
 "call_diver"="ダイバー！"; "call_viber"="バイバー！"; "call_jaja"="ジャージャー！"; "call_seeno"="せーの！"; "call_uryaoi"="ウリャオイ！";
 "idle_saikou"="最高だった"; "idle_toutoi"="推しが尊い"; "idle_genba"="次の現場どこ？"; "idle_buppan"="物販並ばなきゃ";
 "idle_ticket"="チケット取れた？"; "idle_yabai"="やばい"; "idle_uoo"="うおおお";
 "hurt_1"="いてっ"; "hurt_2"="うっ"; "death_1"="ぐあぁ";
 "doutan_1"="同担だ！"; "doutan_2"="仲間だ！"; "yes_1"="ありがとう！"; "yes_2"="交換しよ！";
 "towel_1"="タオル回せー！"; "towel_2"="回せ回せー！"
}
foreach ($k in $lines.Keys) {
  $s.Rate = if ($k -like "call*" -or $k -like "towel*") { 3 } else { 1 }
  $s.SetOutputToWaveFile("$PSScriptRoot\voice\$k.wav")
  $s.Speak($lines[$k])
}
$s.SetOutputToNull()
