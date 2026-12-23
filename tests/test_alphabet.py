from braille_reader.alphabet import LETTERS, cell, decode_line


def decode(*patterns):
    return "".join(decode_line([cell(p) for p in patterns]))


def test_turkish_letters():
    assert decode("16", "126", "35", "246", "146", "1256") == "çğıöşü"


def test_no_two_letters_share_a_pattern():
    assert len(LETTERS) == len(set(LETTERS.values())) == 32


def test_capitals_follow_turkish_rules():
    assert decode("6", "24", "6", "35") == "İI"
    assert decode("6", "6", "13", "24", "") == "Kİ "


def test_numbers_end_at_space():
    assert decode("3456", "1", "245", "2", "15", "", "1") == "10,5 a"


def test_punctuation_depends_on_position():
    assert decode("236", "1", "356") == "“a”"
    assert decode("1", "236") == "a?"
    assert decode("2356", "1", "2356") == "(a)"


def test_circumflex_and_unknown():
    assert decode("4", "1", "123456") == "â□"
