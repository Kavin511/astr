"""Compose Play Store screenshots: brand night-sky background, caption on top, app screen below.

Usage: python3 -I scripts/store/compose_screenshots.py <raw-dir> <lang> <out-dir>
<raw-dir> holds raw-<key>.png phone captures (1080 px wide); <lang> picks the captions below.
Output: 1080x1920 PNGs named NN-<key>.png, in the order of SHOTS.
"""
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
FONTS = os.path.join(ROOT, "app/src/main/res/font")
KOHINOOR = "/System/Library/Fonts/Kohinoor.ttc"

W, H = 1080, 1920
NIGHT = (27, 22, 66)
AMBER = (245, 184, 0)
CREAM = (238, 234, 248)

STATUS_BAR_PX = 128
CROP_TOP = {"en": {"match": 400}, "hi": {"match": 550}}
NAV_HANDLE_PX = 70

SHOTS = ["today", "week", "profile", "panchang", "chart", "match", "languages"]

CAPTIONS = {
    "en": {
        "today": ("Know your day before it starts", "A daily score, with the reason behind it"),
        "week": ("Free weekly horoscope", "Love, career, health and money, scored for you"),
        "profile": ("Your cosmic profile", "Rashi, nakshatra and lagna from your birth time"),
        "panchang": ("Panchang for your city", "Tithi, nakshatra, Rahu kaal and muhurtas"),
        "chart": ("Accurate Vedic kundli", "Swiss Ephemeris with Lahiri ayanamsa"),
        "match": ("36-point Guna Milan", "Kundli matching with a Mangal Dosha check"),
        "languages": ("In your language", "11 Indian languages, from Hindi to Odia"),
    },
    "hi": {
        "today": ("दिन शुरू होने से पहले जानें", "हर दिन का स्कोर, उसके कारण के साथ"),
        "week": ("साप्ताहिक राशिफल, मुफ़्त", "प्रेम, करियर, स्वास्थ्य और धन का स्कोर"),
        "profile": ("आपकी ज्योतिषीय पहचान", "आपके जन्म समय से राशि, नक्षत्र और लग्न"),
        "panchang": ("आपके शहर का पंचांग", "तिथि, नक्षत्र, राहु काल और मुहूर्त"),
        "chart": ("सटीक वैदिक कुंडली", "स्विस एफ़ेमेरिस और लाहिड़ी अयनांश से"),
        "match": ("36 गुणों का मिलान", "मांगलिक दोष जाँच के साथ कुंडली मिलान"),
        "languages": ("अपनी भाषा में", "हिंदी से ओड़िया तक, 11 भारतीय भाषाएँ"),
    },
}


def fonts(lang):
    if lang == "en":
        return (ImageFont.truetype(os.path.join(FONTS, "spectral_bold.ttf"), 84),
                ImageFont.truetype(os.path.join(FONTS, "poppins_regular.ttf"), 40))
    return (ImageFont.truetype(KOHINOOR, 76, index=3, layout_engine=ImageFont.Layout.RAQM),
            ImageFont.truetype(KOHINOOR, 42, index=0, layout_engine=ImageFont.Layout.RAQM))


def background(seed):
    img = Image.new("RGB", (W, H), NIGHT)
    d = ImageDraw.Draw(img)
    rnd = random.Random(seed)
    placed = 0
    while placed < 60:
        x, y, r = rnd.randrange(W), rnd.randrange(0, 520), rnd.choice([1, 1, 2, 2, 3])
        if 90 < y < 330 and 40 < x < W - 40:
            continue
        placed += 1
        d.ellipse((x - r, y - r, x + r, y + r), fill=(255, 255, 255))
    return img


def fit(draw, text, font, max_w):
    size = font.size
    while draw.textlength(text, font=font) > max_w and size > 30:
        size -= 2
        font = font.font_variant(size=size)
    return font


def phone(raw_path, key, lang):
    shot = Image.open(raw_path).convert("RGB")
    shot = shot.crop((0, CROP_TOP.get(lang, {}).get(key, STATUS_BAR_PX), shot.width, shot.height - NAV_HANDLE_PX))
    scale = 900 / shot.width
    shot = shot.resize((900, int(shot.height * scale)), Image.LANCZOS)
    mask = Image.new("L", shot.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, shot.width, shot.height + 60), radius=48, fill=255)
    return shot, mask


def compose(raw_dir, lang, key, index):
    title, sub = CAPTIONS[lang][key]
    img = background(index)
    d = ImageDraw.Draw(img)
    f_title, f_sub = fonts(lang)
    f_title = fit(d, title, f_title, W - 120)
    f_sub = fit(d, sub, f_sub, W - 120)
    d.text((W / 2, 170), title, font=f_title, fill=AMBER, anchor="mm")
    d.text((W / 2, 275), sub, font=f_sub, fill=CREAM, anchor="mm")

    shot, mask = phone(os.path.join(raw_dir, f"raw-{key}.png"), key, lang)
    x, y = (W - shot.width) // 2, 380
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow).rounded_rectangle((x - 6, y - 6, x + shot.width + 6, H + 80), radius=54, fill=(245, 184, 0, 90))
    img = Image.alpha_composite(img.convert("RGBA"), glow.filter(ImageFilter.GaussianBlur(18))).convert("RGB")
    img.paste(shot.crop((0, 0, shot.width, H - y)), (x, y), mask.crop((0, 0, shot.width, H - y)))
    return img


def main(raw_dir, lang, out_dir):
    os.makedirs(out_dir, exist_ok=True)
    for i, key in enumerate(SHOTS, 1):
        if not os.path.exists(os.path.join(raw_dir, f"raw-{key}.png")):
            print("skip (no capture):", key)
            continue
        path = os.path.join(out_dir, f"{i:02d}-{key}.png")
        compose(raw_dir, lang, key, i).save(path, optimize=True)
        print("wrote", path)


if __name__ == "__main__":
    main(*sys.argv[1:4])
