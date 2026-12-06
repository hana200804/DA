from hashlib import sha256

from PIL import Image

from scripts.upload_sign_icons import ICONS
from signa_ai.labels import load_label_map


def test_sign_icons_match_labels_and_attribution():
    bundle = ICONS.parent
    codes = {item.code for item in load_label_map().classes}
    attribution = {}
    for line in (bundle / "ATTRIBUTION.md").read_text().splitlines():
        if line.startswith("| `"):
            code, *_, hash128, hash256 = line.strip("|").split("|")
            code = code.strip().strip("`")
            assert code not in attribution
            attribution[code] = [value.strip().strip("`") for value in (hash128, hash256)]
    assert attribution.keys() == codes

    for index, size in enumerate((128, 256)):
        images = {path.stem: path for path in (bundle / str(size)).glob("*.png")}
        assert images.keys() == codes
        for code, path in images.items():
            assert sha256(path.read_bytes()).hexdigest() == attribution[code][index], code
            with Image.open(path) as icon:
                assert icon.format == "PNG" and icon.size == (size, size), code
                assert icon.mode == "RGBA" and icon.getchannel("A").getextrema() == (0, 255), code
