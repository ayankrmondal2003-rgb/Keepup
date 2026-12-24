"""Turns ../html into ../pictures (2 px per dp) with Chrome, and draws ../overview.jpg.

    python render.py                 every screen
    python render.py 01 02_Ranks     only names that start like this
Needs Pillow, Google Chrome and a connection (the pages load Figtree and Inter from Google Fonts).
"""
import os, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
CHROME = os.environ.get("CHROME", r"C:\Program Files\Google\Chrome\Application\chrome.exe")
LANES = 4
ROWS = [
    ("Progress", ["01_Progress", "01b_Progress_week", "01c_Progress_month", "01d_Progress_all_time", "01e_Progress_end"]),
    ("Record", ["03_Record", "03b_Record_options", "03c_In_session", "03d_Resting_screen", "03e_Take_a_break", "03f_On_a_break"]),
    ("Studio", ["04_Studio", "04a_Studio_scrolled", "04b_Creating", "04c_Time-lapse_studio", "04d_Time-lapse_studio_scrolled", "04e_Share", "04f_New_record"]),
    ("Ranks, Profile, first launch", ["02_Ranks", "02b_Ranks_scrolled", "05_Profile", "05b_Profile_scrolled", "05c_Settings", "06_Splash", "06b_First_launch"]),
]


def shoot(name, profile):
    page = "file:///" + os.path.join(ROOT, "html", name + ".html").replace("\\", "/").replace(" ", "%20")
    shot = os.path.join(profile, name + ".png")
    subprocess.run([CHROME, "--headless=new", "--hide-scrollbars", f"--user-data-dir={profile}", "--force-device-scale-factor=2",
                    "--window-size=700,1000", "--virtual-time-budget=6000", f"--screenshot={shot}", page], capture_output=True, timeout=60)
    picture = Image.open(shot).convert("RGB").crop((0, 0, 780, 1688))
    picture.save(os.path.join(ROOT, "pictures", name + ".jpg"), quality=92, subsampling=0, optimize=True)


def lane(names):
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as profile:
        for name in names:
            shoot(name, profile)


def overview():
    w, h, gap = 312, 675, 24
    sheet = Image.new("RGB", (gap + 7 * (w + gap), gap + len(ROWS) * (h + 74)), "#1C1E19")
    draw, font = ImageDraw.Draw(sheet), ImageFont.truetype("segoeuib.ttf", 26)
    for r, (title, names) in enumerate(ROWS):
        y = gap + r * (h + 74)
        draw.text((gap, y), title, font=font, fill="#F7F9F1")
        for i, name in enumerate(names):
            picture = Image.open(os.path.join(ROOT, "pictures", name + ".jpg")).resize((w, h), Image.LANCZOS)
            sheet.paste(picture, (gap + i * (w + gap), y + 46))
    sheet.save(os.path.join(ROOT, "overview.jpg"), quality=90, subsampling=0, optimize=True)


if __name__ == "__main__":
    os.makedirs(os.path.join(ROOT, "pictures"), exist_ok=True)
    pages = sorted(f[:-5] for f in os.listdir(os.path.join(ROOT, "html")) if f.endswith(".html"))
    wanted = [p for p in pages if not sys.argv[1:] or any(p.startswith(a) for a in sys.argv[1:])]
    with ThreadPoolExecutor(LANES) as pool:
        list(pool.map(lane, [wanted[k::LANES] for k in range(LANES)]))
    if all(os.path.exists(os.path.join(ROOT, "pictures", p + ".jpg")) for _, row in ROWS for p in row):
        overview()
    print(len(wanted), "pictures")
