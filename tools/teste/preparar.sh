#!/usr/bin/env bash
# Gera as capas e os vídeos do servidor de teste. Uso: preparar.sh PASTA
set -euo pipefail
pasta="$1"
mkdir -p "$pasta/video"
python3 "$(dirname "$0")/midia.py" "$pasta"
cena="$pasta/capas/fundo1.jpg"
ffmpeg -y -loglevel error -loop 1 -i "$cena" -f lavfi -i "sine=frequency=220:sample_rate=44100" \
  -vf "scale=1280:720,zoompan=z='min(zoom+0.0006,1.25)':d=1:s=1280x720:fps=24,format=yuv420p" \
  -t 90 -c:v libx264 -preset veryfast -g 48 -c:a aac -movflags +faststart "$pasta/video/filme.mp4"
# O "canal ao vivo" é o mesmo vídeo em HLS, reproduzido em laço por um ffmpeg que fica rodando.
nohup ffmpeg -loglevel error -re -stream_loop -1 -i "$pasta/video/filme.mp4" -c copy -f hls -hls_time 2 -hls_list_size 6 \
  -hls_flags delete_segments "$pasta/video/aovivo.m3u8" > /dev/null 2>&1 &
