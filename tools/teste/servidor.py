#!/usr/bin/env python3
"""Servidor Xtream Codes de mentira, para testar o app sem conta nenhuma.

Uso: python3 servidor.py PASTA [PORTA]
Usuário: teste    Senha: senha-de-teste
Os títulos são inventados. PASTA recebe as capas e os vídeos gerados pelo preparar.sh.
"""
import base64
import json
import random
import sys
import time
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

FOLDER = Path(sys.argv[1]).resolve()
PORT = int(sys.argv[2]) if len(sys.argv) > 2 else 8080
USER, PASSWORD = "teste", "senha-de-teste"
NOW = int(time.time())

MOVIES = [
    "Maré de Vidro", "O Último Trem de Sal", "Noite em Araruna", "Coração de Lata", "A Casa dos Relógios",
    "Vento Norte", "Domingo Sem Fim", "Os Astronautas do Sertão", "Cidade Submersa", "Fogo de Palha",
    "A Menina e o Farol", "Corrida das Onças", "Três Luas", "Silêncio no Estádio", "O Cartógrafo",
    "Jardim Elétrico", "Ponte Quebrada", "Zero Hora em Belém", "O Ladrão de Nuvens", "Estrada de Tijolo",
]
SERIES = ["Distrito Lunar", "As Irmãs Tavares", "Operação Jabuti", "Hospital das Artes", "Ilha do Meio", "Os Impostores", "Madrugada FM", "Terra Alta"]
CHANNELS = ["Canal Aurora", "Praça TV", "Esporte Livre", "Notícia Já", "Filmes da Noite", "Mundo Bicho", "Cozinha de Casa", "Ritmo", "TV Lagoa", "Infantil Balão", "Documenta", "Retrô"]
PLOT = "Quando a cidade acorda sem nenhum som, uma técnica de rádio aposentada descobre que é a única pessoa capaz de ouvir o que está chegando pelo mar."


def host(handler):
    return f"http://{handler.headers.get('Host', f'127.0.0.1:{PORT}')}"


def movies(base):
    rng = random.Random(1)
    return [{
        "num": i + 1, "name": name, "stream_id": 100 + i, "stream_icon": f"{base}/capas/filme{i}.jpg",
        "rating": str(round(rng.uniform(6, 9.5), 1)), "added": str(NOW - i * 5000), "category_id": str(1 + i % 3),
        "container_extension": "mp4", "year": str(2014 + i % 12),
    } for i, name in enumerate(MOVIES)]


def series(base):
    return [{
        "num": i + 1, "name": name, "series_id": 300 + i, "cover": f"{base}/capas/serie{i}.jpg", "plot": PLOT,
        "rating": "8.1", "last_modified": str(NOW - i * 7000), "category_id": str(1 + i % 2), "releaseDate": "2023-04-02",
        "backdrop_path": [f"{base}/capas/fundo{i % 4}.jpg"],
    } for i, name in enumerate(SERIES)]


def live(base):
    return [{
        "num": i + 1, "name": name, "stream_id": 500 + i, "stream_icon": f"{base}/capas/canal{i}.png",
        "category_id": str(1 + i % 3), "epg_channel_id": f"canal{i}",
    } for i, name in enumerate(CHANNELS)]


def answer(action, query, base):
    def categories(*names):
        return [{"category_id": str(i + 1), "category_name": name, "parent_id": 0} for i, name in enumerate(names)]

    if action == "get_live_categories":
        return categories("Abertos", "Esportes", "Variedades")
    if action == "get_vod_categories":
        return categories("Drama", "Aventura", "Ficção científica")
    if action == "get_series_categories":
        return categories("Nacionais", "Suspense")
    if action == "get_live_streams":
        return live(base)
    if action == "get_vod_streams":
        return movies(base)
    if action == "get_series":
        return series(base)
    if action == "get_vod_info":
        number = int(query["vod_id"]) - 100
        return {
            "info": {"plot": PLOT, "genre": "Drama, Mistério", "cast": "Lia Moraes, Otto Prado, Nina Sá", "director": "Caio Brandão",
                     "duration_secs": 6240, "rating": "7.9", "releasedate": "2021-08-10", "backdrop_path": [f"{base}/capas/fundo{number % 4}.jpg"]},
            "movie_data": {"stream_id": number + 100, "container_extension": "mp4"},
        }
    if action == "get_series_info":
        return {
            "info": {"plot": PLOT, "genre": "Suspense", "cast": "Lia Moraes, Otto Prado", "releaseDate": "2023-04-02", "rating": "8.1",
                     "backdrop_path": [f"{base}/capas/fundo1.jpg"]},
            "episodes": {str(season): [{
                "id": str(9000 + season * 100 + number), "episode_num": number, "season": season, "container_extension": "mp4",
                "title": f"Série - S{season:02}E{number:02} - {title}",
                "info": {"duration_secs": 2700, "plot": "A equipe descobre uma porta que não estava na planta.", "movie_image": f"{base}/capas/fundo{number % 4}.jpg"},
            } for number, title in enumerate(["A Chegada", "Linha Cruzada", "O Porão", "Maré Baixa"], 1)] for season in (1, 2)},
        }
    if action == "get_short_epg":
        start = NOW - 1500
        names = ["Manhã em Movimento", "Jornal da Praça", "Sessão Coruja"]
        return {"epg_listings": [{
            "title": base64.b64encode(name.encode()).decode(), "description": "",
            "start_timestamp": str(start + i * 3600), "stop_timestamp": str(start + (i + 1) * 3600),
        } for i, name in enumerate(names)]}
    return []


class Handler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(FOLDER), **kwargs)

    def do_GET(self):
        url = urlparse(self.path)
        parts = [p for p in url.path.split("/") if p]
        if url.path == "/player_api.php":
            query = {k: v[0] for k, v in parse_qs(url.query).items()}
            if (query.get("username"), query.get("password")) != (USER, PASSWORD):
                return self.reply({"user_info": {"auth": 0}})
            action = query.get("action")
            if action is None:
                return self.reply({
                    "user_info": {"auth": 1, "status": "Active", "exp_date": str(NOW + 90 * 86400), "active_cons": "1",
                                  "max_connections": "2", "allowed_output_formats": ["m3u8", "ts"]},
                    "server_info": {"url": "teste"},
                })
            return self.reply(answer(action, query, host(self)))
        if parts and parts[0] in ("movie", "series", "live"):
            if parts[1:3] != [USER, PASSWORD]:
                return self.send_error(403)
            self.send_response(302)
            self.send_header("Location", "/video/aovivo.m3u8" if parts[0] == "live" else "/video/filme.mp4")
            self.end_headers()
            return None
        return super().do_GET()

    def reply(self, data):
        body = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
