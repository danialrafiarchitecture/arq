import argparse
import concurrent.futures
import os
import subprocess
import sys
import tempfile
from pathlib import Path
from PIL import Image

EDGE_PATH = r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"

BRAND_IDS = [
    # 12 banks
    "bca", "mandiri", "bni", "bri", "bsi", "cimb",
    "jago", "seabank", "jenius", "blu", "permata", "ocbc",
    # 6 e-wallets / paylater
    "gopay", "ovo", "dana", "shopeepay", "linkaja", "kredivo",
    # 3 networks
    "visa", "mastercard", "gpn",
]

HTML_TEMPLATE = """<!doctype html>
<html>
<head>
<meta charset="utf-8">
<style>
  html, body {{
    margin: 0;
    padding: 0;
    width: 100%;
    height: 100%;
    background: transparent !important;
    overflow: hidden;
  }}
  .wrap {{
    width: {canvas}px;
    height: {canvas}px;
    display: flex;
    align-items: center;
    justify-content: center;
    background: transparent;
  }}
  img {{
    width: {target}px;
    height: {target}px;
    object-fit: contain;
    display: block;
  }}
</style>
</head>
<body>
  <div class="wrap">
    <img src="{svg_uri}" alt="" />
  </div>
</body>
</html>
"""


def render_one(task):
    svg_path, out_path, tmp_root, canvas_size, target_size, margin = task
    work_dir = Path(tempfile.mkdtemp(dir=tmp_root))
    profile_dir = work_dir / "edge_profile"
    html_path = work_dir / "render.html"
    png_path = work_dir / "raw.png"

    svg_uri = svg_path.resolve().as_uri()
    html_path.write_text(
        HTML_TEMPLATE.format(canvas=canvas_size, target=target_size, svg_uri=svg_uri),
        encoding="utf-8",
    )

    cmd = [
        EDGE_PATH,
        "--headless",
        "--disable-gpu",
        "--no-first-run",
        "--no-default-browser-check",
        "--disable-extensions",
        "--hide-scrollbars",
        "--default-background-color=00000000",
        f"--user-data-dir={profile_dir}",
        f"--window-size={canvas_size},{canvas_size}",
        f"--screenshot={png_path}",
        html_path.resolve().as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True, check=False)
    if res.returncode != 0 or not png_path.exists():
        raise RuntimeError(
            f"Edge failed for {svg_path}: rc={res.returncode}\n{res.stderr}"
        )

    with Image.open(png_path) as im:
        rgba = im.convert("RGBA")
        # Verify corner transparency before crop
        corners = [
            rgba.getpixel((0, 0)),
            rgba.getpixel((rgba.width - 1, 0)),
            rgba.getpixel((0, rgba.height - 1)),
            rgba.getpixel((rgba.width - 1, rgba.height - 1)),
        ]
        if any(c[3] != 0 for c in corners):
            raise RuntimeError(
                f"Opaque corner detected for {svg_path}: corners={corners}"
            )
        bbox = rgba.getbbox()
        if not bbox:
            raise RuntimeError(f"Empty/fully transparent render for {svg_path}")
        left = max(0, bbox[0] - margin)
        top = max(0, bbox[1] - margin)
        right = min(rgba.width, bbox[2] + margin)
        bottom = min(rgba.height, bbox[3] + margin)
        cropped = rgba.crop((left, top, right, bottom))
        out_path.parent.mkdir(parents=True, exist_ok=True)
        cropped.save(out_path, format="WEBP", lossless=True, quality=100, method=6)
        return out_path.name, cropped.size, cropped.mode


def main():
    parser = argparse.ArgumentParser(description="Render SVG brand logos to transparent lossless WebP.")
    parser.add_argument("--repo-root", default=".", help="Repository root directory")
    parser.add_argument("--only", nargs="*", help="Optional subset of brand IDs to render")
    parser.add_argument("--workers", type=int, default=4, help="Parallel Edge workers")
    parser.add_argument("--canvas", type=int, default=900, help="Edge viewport size")
    parser.add_argument("--target", type=int, default=640, help="Target SVG box size inside viewport")
    parser.add_argument("--margin", type=int, default=4, help="Transparent margin around tight bbox")
    args = parser.parse_args()

    root = Path(args.repo_root).resolve()
    svg_root = root / "assets" / "brand-logos"
    out_dir = root / "app" / "src" / "main" / "res" / "drawable-nodpi"

    ids = args.only if args.only else BRAND_IDS
    tasks = []
    with tempfile.TemporaryDirectory() as tmp_root:
        for brand_id in ids:
            for variant in ("color", "white"):
                svg_path = svg_root / variant / f"{brand_id}.svg"
                if not svg_path.exists():
                    raise FileNotFoundError(f"Missing SVG: {svg_path}")
                out_path = out_dir / f"brand_{brand_id}_{variant}.webp"
                tasks.append((svg_path, out_path, tmp_root, args.canvas, args.target, args.margin))

        with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as pool:
            futures = [pool.submit(render_one, t) for t in tasks]
            for fut in concurrent.futures.as_completed(futures):
                name, size, mode = fut.result()
                print(f"OK {name}: {size[0]}x{size[1]} {mode}")


if __name__ == "__main__":
    main()
