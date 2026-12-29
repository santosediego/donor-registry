#!/usr/bin/env python3
"""Monta o corpo de POST /api/setup/restore a partir de um backup e da senha dele.

Formato: 2 bytes (big-endian) com o tamanho da senha em UTF-8, a senha e o arquivo.
Uso: python3 build-restore-body.py backup.drbak corpo.bin

O arquivo de saída contém a senha em texto legível: apague-o depois de restaurar.
"""
import argparse
import getpass
import os
import struct
import sys

MAX_PASSWORD_BYTES = 1024


def main():
    parser = argparse.ArgumentParser(description="Monta o corpo da restauração de backup.")
    parser.add_argument("backup", help="arquivo .drbak gerado pelo Export backup")
    parser.add_argument("output", help="arquivo a criar com o corpo da requisição")
    args = parser.parse_args()

    with open(args.backup, "rb") as source:
        backup = source.read()

    # getpass não mostra o que é digitado, e a senha não fica no histórico do terminal
    password = getpass.getpass("Senha do backup: ").encode("utf-8")
    if not 0 < len(password) <= MAX_PASSWORD_BYTES:
        sys.exit(f"A senha deve ter de 1 a {MAX_PASSWORD_BYTES} bytes.")

    # Só o dono lê; O_EXCL impede sobrescrever um arquivo que já existe
    try:
        descriptor = os.open(args.output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    except FileExistsError:
        sys.exit(f"{args.output} já existe: apague-o ou escolha outro nome.")
    with os.fdopen(descriptor, "wb") as target:
        target.write(struct.pack(">H", len(password)) + password + backup)

    print(f"Corpo gravado em {args.output}. Ele contém a senha: apague depois de usar.")


if __name__ == "__main__":
    main()
