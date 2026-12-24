"""Türkçe Braille (kısaltmasız) tablosu ve hücre -> metin çözümlemesi.

Bir hücre, kabarık nokta numaralarının kümesidir:

    1 4
    2 5
    3 6

Kaynaklar:
* MEB, "Görme Engellilere Okuma Yazma Öğretim Kılavuzu", VI.2 noktalama tablosu
* liblouis tr.ctb (harfler)
Hece kısaltmaları kapsam dışıdır.
"""


def cell(dots: str) -> frozenset:
    return frozenset(int(d) for d in dots)


LETTERS = {
    cell(d): ch
    for ch, d in {
        "a": "1", "b": "12", "c": "14", "ç": "16", "d": "145", "e": "15",
        "f": "124", "g": "1245", "ğ": "126", "h": "125", "ı": "35", "i": "24",
        "j": "245", "k": "13", "l": "123", "m": "134", "n": "1345", "o": "135",
        "ö": "246", "p": "1234", "q": "12345", "r": "1235", "s": "234",
        "ş": "146", "t": "2345", "u": "136", "ü": "1256", "v": "1236",
        "w": "2456", "x": "1346", "y": "13456", "z": "1356",
    }.items()
}

PUNCTUATION = {
    cell("2"): ",", cell("23"): ";", cell("25"): ":", cell("256"): ".",
    cell("236"): "?", cell("235"): "!", cell("3"): "'", cell("36"): "-",
    cell("356"): "”", cell("2356"): "(",
}

DIGITS = {cell(d): n for d, n in zip(
    ["245", "1", "12", "14", "145", "15", "124", "1245", "125", "24"], "0123456789")}

CAPITAL = cell("6")
NUMBER = cell("3456")
CIRCUMFLEX = cell("4")
CIRCUMFLEXED = {"a": "â", "i": "î", "u": "û"}
UNKNOWN = "□"


def turkish_upper(ch: str) -> str:
    return {"i": "İ", "ı": "I"}.get(ch, ch.upper())


def decode_line(cells: list) -> list:
    """Bir satırdaki hücreleri çözer.

    cells: her eleman bir nokta kümesi; boş küme = boşluk.
    Dönüş: hücre sayısı kadar metin parçası (işaret hücreleri "" olur).
    """
    out = []
    capital = all_caps = number = circumflex = False
    for i, c in enumerate(cells):
        previous = cells[i - 1] if i else frozenset()
        following = cells[i + 1] if i + 1 < len(cells) else frozenset()
        word_start = not previous

        if not c:
            out.append(" ")
            capital = all_caps = number = circumflex = False
            continue
        if number:
            if c in DIGITS:
                out.append(DIGITS[c])
                continue
            # Ondalık virgül, binlik nokta ve tarih çizgisi sayıyı bölmez.
            if c in (cell("2"), cell("256"), cell("36")) and following in DIGITS:
                out.append(PUNCTUATION[c])
                continue
            number = False
        if c == NUMBER:
            number = True
            out.append("")
        elif c == CAPITAL:
            all_caps = all_caps or previous == CAPITAL
            capital = True
            out.append("")
        elif c == CIRCUMFLEX:
            circumflex = True
            out.append("")
        elif c in LETTERS:
            ch = LETTERS[c]
            if circumflex:
                ch = CIRCUMFLEXED.get(ch, UNKNOWN)
            if capital or all_caps:
                ch = turkish_upper(ch)
            out.append(ch)
            capital = circumflex = False
        elif c in PUNCTUATION:
            ch = PUNCTUATION[c]
            # Aynı desen kelime başında açma, sonunda kapama/soru işaretidir.
            if c == cell("236") and word_start:
                ch = "“"
            elif c == cell("2356") and not word_start:
                ch = ")"
            out.append(ch)
        else:
            out.append(UNKNOWN)
    return out
