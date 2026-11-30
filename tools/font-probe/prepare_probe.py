"""Fetch immutable official inputs for the minimal JetBrains/LXGW native probe.

Requires Python 3 and curl. TLS verification remains enabled. No proxy credentials
are stored here. The caller's normal curl proxy/certificate configuration applies.
"""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import argparse
import hashlib
import subprocess
import zipfile

PROBE = Path(__file__).resolve().parent
JBM = "https://raw.githubusercontent.com/JetBrains/JetBrainsMono/19371302b95d218af43299bce79ddbddd0bc364d/fonts/ttf/"
LXGW = "https://raw.githubusercontent.com/lxgw/LxgwBright-Code/6e94742c2d741e77dafdb11322f4c64b4ea3058a/LxgwBrightCodeGB/"

FONT_INPUTS = [
    ("JetBrainsMono-Regular.ttf", JBM+"JetBrainsMono-Regular.ttf", "e6fd0d7e91550b3ed2b735d4312474362c4716edc4fc0577a0f61ed782d5aed1"),
    ("JetBrainsMono-Bold.ttf", JBM+"JetBrainsMono-Bold.ttf", "d22c4f3821d725eb01210d278d95dfcfcaadc34699a06658d47c8a5cc5830ada"),
    ("JetBrainsMono-Italic.ttf", JBM+"JetBrainsMono-Italic.ttf", "6dc8e1322d4b2013b64e277bf66abc6748207c46a590471d4296876c2c235d0c"),
    ("JetBrainsMono-BoldItalic.ttf", JBM+"JetBrainsMono-BoldItalic.ttf", "cec9b489af5c98a94cb8d8d8708ef1640cca0f296b207de1f50b2dd95e967bdf"),
    ("lxgw/LXGWBrightCodeGB-Regular.ttf", LXGW+"LXGWBrightCodeGB-Regular.ttf", "9924ab140a61f29e50bb1084f7cd4d2d140b5d4f4c408a024b7662190bcac2ba"),
    ("lxgw/LXGWBrightCodeGB-Italic.ttf", LXGW+"LXGWBrightCodeGB-Italic.ttf", "4e3f5fd383abff613b52e07e2869c497c58fab9773faf34626e6aff03ebdc822"),
]
AAR_INPUTS = [
    ("monitor", "https://dl.google.com/dl/android/maven2/androidx/test/monitor/1.8.0/monitor-1.8.0.aar", "56cb7496a06d9f2dca7d3ff76c50a8a30bd18e00a24a3b267d5a31437b278e67"),
    ("espresso-idling-resource", "https://dl.google.com/dl/android/maven2/androidx/test/espresso/espresso-idling-resource/3.7.0/espresso-idling-resource-3.7.0.aar", "5ff62326b49c308c1d060466ae3cf4aa0e3deaf9295f077a6886048dda3e9b14"),
]

def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def fetch_verified(path, url, expected):
    path.parent.mkdir(parents=True,exist_ok=True)
    if path.is_file() and digest(path)==expected:
        return
    temporary=path.with_suffix(path.suffix+".partial")
    try:
        subprocess.run(["curl","--fail","--silent","--show-error","--location","--max-time","120","--output",str(temporary),url],check=True)
        actual=digest(temporary)
        if actual!=expected:
            raise ValueError(f"Checksum mismatch for {path.name}: {actual}")
        temporary.replace(path)
    finally:
        temporary.unlink(missing_ok=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--font-root",type=Path,default=PROBE/"fonts")
    args=parser.parse_args()
    def font(job):
        name,url,sha=job
        fetch_verified(args.font_root/name,url,sha)
        print("Verified",name)
    with ThreadPoolExecutor(max_workers=3) as pool:
        list(pool.map(font,FONT_INPUTS))
    for name,url,sha in AAR_INPUTS:
        path=PROBE/"libs"/(name+".aar")
        fetch_verified(path,url,sha)
        with zipfile.ZipFile(path) as archive:
            (PROBE/"libs"/(name+".jar")).write_bytes(archive.read("classes.jar"))
        print("Verified",name)

if __name__=="__main__":
    main()
