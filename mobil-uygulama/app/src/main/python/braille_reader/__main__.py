"""Kullanım: python -m braille_reader goruntu.jpg"""
import json
import sys

from .pipeline import read_braille_file

if len(sys.argv) != 2:
    sys.exit(__doc__)
sys.stdout.reconfigure(encoding="utf-8")
result = read_braille_file(sys.argv[1])
print(json.dumps(result, ensure_ascii=False, indent=2))
sys.exit(0 if result["success"] else 1)
