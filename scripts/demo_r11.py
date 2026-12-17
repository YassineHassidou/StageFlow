"""Démonstration Windows R11 sur la boucle locale. Aucune connexion SMTP sortante."""
import argparse
import base64
from email import policy
from email.parser import BytesParser
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import os
from pathlib import Path
import secrets
import shutil
import socket
import socketserver
import subprocess
import tempfile
import threading
import time
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
HOST = "127.0.0.1"
PORT = 18081
FRONT = 5175


class Site(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(args[2].directory), **kwargs)

    def log_message(self, *args):
        pass

    def do_GET(self):
        if not self.path.startswith("/assets/") and not Path(self.translate_path(self.path)).is_file():
            self.path = "/index.html"
        super().do_GET()


class Capture(socketserver.StreamRequestHandler):
    """Dialogue SMTP minimal, sans relais, pour comptes fictifs uniquement."""
    def repondre(self, ligne):
        self.wfile.write((ligne + "\r\n").encode("ascii"))

    def handle(self):
        dossier = self.server.directory
        self.connection.settimeout(30)
        if (dossier / "panne").exists():
            self.repondre("421 Indisponible")
            return
        self.repondre("220 localhost")
        while commande := self.rfile.readline(4096):
            if commande.startswith(b"QUIT"):
                self.repondre("221 OK")
                return
            if commande.startswith(b"DATA"):
                self.repondre("354 OK")
                contenu = bytearray()
                while ligne := self.rfile.readline(4096):
                    if ligne == b".\r\n":
                        break
                    contenu.extend(ligne[1:] if ligne.startswith(b"..") else ligne)
                    if len(contenu) > 18 * 1024 * 1024:
                        self.repondre("552 5.3.4 Message trop grand")
                        return
                else:
                    return
                message = BytesParser(policy=policy.default).parsebytes(contenu)
                piece = next(message.iter_attachments(), None)
                if not piece or piece.get_content_type() != "application/pdf":
                    self.repondre("550 PDF attendu")
                    return
                identifiant = secrets.token_hex(8)
                (dossier / (identifiant + ".eml")).write_bytes(contenu)
                (dossier / (identifiant + ".pdf")).write_bytes(piece.get_payload(decode=True))
                print("Capture locale", identifiant, flush=True)
            self.repondre("250 localhost")


def demarrer_api(dossier, classe, environnement):
    commande = ["java", "-cp", classe, "com.stageflow.StageFlowApplication",
                "--server.address=" + HOST, "--server.port=" + str(PORT),
                "--spring.datasource.url=jdbc:h2:file:./demo;MODE=MySQL",
                "--app.upload-dir=./uploads", "--spring.jpa.show-sql=false"]
    with (dossier / "spring.log").open("ab") as sortie:
        return subprocess.Popen(commande, cwd=dossier, env=environnement, stdout=sortie,
                                stderr=subprocess.STDOUT)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--frontend", type=Path, default=ROOT.parent / "StageFlow FE")
    parser.add_argument("--log", action="store_true", help="Simulation LOG sans capture")
    options = parser.parse_args()
    rapport = ROOT / "target/surefire-reports/TEST-com.stageflow.controller.StageFlowR11IntegrationTest.xml"
    if not rapport.is_file():
        raise SystemExit("Exécutez d’abord .\\mvnw.cmd test dans le backend.")
    classe = ET.parse(rapport).find(".//property[@name='java.class.path']").get("value")
    dossier = Path(tempfile.mkdtemp(prefix="stageflow-demo-"))
    print("Dossier isolé", dossier, flush=True)
    # Le build va dans un répertoire neuf. Le dist du projet reste intact.
    environnement = os.environ.copy()
    environnement["VITE_API_URL"] = f"http://{HOST}:{PORT}"
    subprocess.run([shutil.which("npm.cmd") or "npm", "run", "build", "--", "--outDir", str(dossier / "site")],
                   cwd=options.frontend.resolve(), env=environnement, check=True)
    with ThreadingHTTPServer((HOST, FRONT), Site) as web, socketserver.ThreadingTCPServer((HOST, 0), Capture) as smtp:
        web.directory = dossier / "site"
        smtp.directory = dossier
        with socket.socket() as controle:
            controle.bind((HOST, PORT))
        for serveur in (smtp, web):
            threading.Thread(target=serveur.serve_forever, daemon=True).start()
        # Ne pas hériter des réglages du serveur de l'utilisateur.
        env = {k: v for k, v in os.environ.items() if not k.upper().startswith(("STAGEFLOW_", "SPRING_", "APP_"))}
        env.update(STAGEFLOW_ADMIN_EMAIL="admin-r11@example.test", STAGEFLOW_ADMIN_PASSWORD="DemoR11-test-2026",
                   STAGEFLOW_ADMIN_NOM="Administrateur R11",
                   STAGEFLOW_JWT_SECRET=base64.b64encode(secrets.token_bytes(48)).decode(),
                   STAGEFLOW_MAIL_MODE="LOG" if options.log else "SMTP", STAGEFLOW_MAIL_HOST=HOST,
                   STAGEFLOW_MAIL_PORT=str(smtp.server_address[1]), STAGEFLOW_MAIL_AUTH="false",
                   STAGEFLOW_MAIL_SECURITY="LOCAL", STAGEFLOW_MAIL_FROM="stageflow@example.test",
                   STAGEFLOW_MAIL_CC_ENTREPRISE="true")
        while True:
            processus = demarrer_api(dossier, classe, env)
            try:
                for _ in range(240):
                    if processus.poll() is not None:
                        raise SystemExit("Démarrage impossible. Consultez spring.log dans le dossier isolé.")
                    try:
                        with socket.create_connection((HOST, PORT), timeout=1):
                            break
                    except OSError:
                        time.sleep(.5)
                else:
                    raise SystemExit("Le backend ne répond pas.")
                print(f"StageFlow disponible sur http://{HOST}:{FRONT}  |  Mode {env['STAGEFLOW_MAIL_MODE']}", flush=True)
                while not (dossier / "restart").exists() and not (dossier / "stop").exists():
                    if processus.poll() is not None:
                        raise SystemExit("Arrêt du backend. Consultez spring.log.")
                    time.sleep(.5)
            except KeyboardInterrupt:
                return
            finally:
                if processus.poll() is None:
                    processus.terminate()
                    processus.wait(timeout=30)
            if (dossier / "stop").exists():
                return
            (dossier / "restart").unlink()


if __name__ == "__main__":
    main()
