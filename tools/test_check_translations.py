"""Check which drawing names count as mentioning Bavaria."""
import unittest

from check_translations import mentions_bavaria


class MentionsBavariaTest(unittest.TestCase):
    def test_finds_every_language_and_script(self):
        for name in ("Bavarian hat", "Daga de caza bávara", "SOMBRERO BÁVARO", "Taza de Baviera", "Tasse bavaroise",
                     "Chapeau de Bavière", "Topi Bavaria", "Bayersk keramikmugg", "Bayerischer Hut", "Bayrische Tracht",
                     "バイエルンの民族帽", "ババリアの帽子", "바이에른 모자", "巴伐利亚马克杯"):
            with self.subTest(name):
                self.assertTrue(mentions_bavaria(name))

    def test_reads_the_name_as_android_displays_it(self):
        self.assertTrue(mentions_bavaria(r"Daga de caza b\u00e1vara"))
        self.assertTrue(mentions_bavaria("Daga de caza ba\u0301vara"))

    def test_accepts_regional_and_similar_words(self):
        for name in ("Haferl mug", "Lederhosen", "Schuhplattler dancer", "Wolpertinger", "Pie bavarde"):
            with self.subTest(name):
                self.assertFalse(mentions_bavaria(name))


if __name__ == "__main__":
    unittest.main()
