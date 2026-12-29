"""Generates AllPlaces.kt from an OpenStreetMap Overpass export of named places around UM.

Usage: python build_places.py overpass_export.json ../app/src/main/java/com/um/coolspot/data/AllPlaces.kt

Overpass query: [out:json];(nwr["name"](3.109,101.643,3.136,101.6645););out center tags;
Map data (c) OpenStreetMap contributors, ODbL.
"""
import json
import math
import re
import sys

# Rough outline of the campus and UM Medical Centre. It keeps out Kerinchi, KL Gateway and PJ.
# North edge raised to 3.1360 so the northern colleges and Academy of Islamic Studies are inside.
CAMPUS = [
    (3.1360, 101.6470), (3.1360, 101.6625), (3.1250, 101.6640), (3.1170, 101.6640),
    (3.1115, 101.6565), (3.1115, 101.6505), (3.1195, 101.6490), (3.1205, 101.6445),
]

SKIP_NAMES = re.compile(
    r"pencawang|tangki|rumah pengetua|parking lot|keempat|kelima|kesepuluh|^kolej kediaman pertama$|"
    r"kl gateway|residensi kerinchi|tapak evo|stadium hoki|phileo|kompleks kesihatan|"
    r"^(blok|block|dewan|bilik|menara|kafeteria)?\s*[a-z]?\d*$|^blok [a-z0-9]+( .*)?$|dobi layan diri|"
    r"\(dari |\(ke |pondok pengawal|rumah pam|stor|tandas|lrt|mrt|plaza tol|perodua|cooling tower|gas room|"
    r"^dapur$|electric centre|^cell |^bunker$|^i04|pump house|flat penyelia|^nurser|^universiti malaya$|um kl gate|"
    r"soft space|kedai kl|institut pendidikan guru|rumah rehat pekerja|^sayap k|^stabak$|^pejabat$|pondok polis|"
    r"faculty of creative arts|→|^taman$|^setor |^p01",
    re.IGNORECASE,
)
SKIP_TAGS = {"highway", "railway", "waterway", "boundary", "power", "barrier", "place"}
CODE_PREFIX = re.compile(r"^[A-Z]{1,2}\d{1,2}\s*-\s*")


def inside(lat, lon):
    hit = False
    for (a_lat, a_lon), (b_lat, b_lon) in zip(CAMPUS, CAMPUS[1:] + CAMPUS[:1]):
        if (a_lat > lat) != (b_lat > lat):
            if lon < (b_lon - a_lon) * (lat - a_lat) / (b_lat - a_lat) + a_lon:
                hit = not hit
    return hit


def metres(a, b):
    return math.hypot((a[0] - b[0]) * 111320, (a[1] - b[1]) * 111320 * math.cos(math.radians(a[0])))


def category(name, tags):
    n = name.lower()
    amenity = tags.get("amenity", "")
    building = tags.get("building", "")
    leisure = tags.get("leisure", "")
    if tags.get("highway") == "bus_stop" or tags.get("public_transport") or "terminal bas" in n:
        return "BUS"
    if n == "outdoor gym":
        return "SPORTS"
    if re.match(r"fakulti|jabatan", n) and "pentadbiran" not in n:
        return "FACULTY"
    if amenity == "parking" or re.search(r"\bparkir\b|tempat letak", n):
        return "PARKING"
    if amenity == "library" or "perpustakaan" in n or "library" in n:
        return "LIBRARY"
    if amenity in ("cafe", "restaurant", "fast_food", "food_court") or re.search(
        r"kafe|cafe|kantin|selera|dewan makan|restoran", n
    ):
        return "CAFE"
    if amenity in ("place_of_worship",) or building == "mosque" or re.search(r"surau|musolla|masjid|temple|kuil", n):
        return "PRAYER"
    if amenity in ("clinic", "hospital", "doctors", "pharmacy", "dentist") or building == "hospital" or re.search(
        r"klinik|perubatan|ppum|ummc|hospital|farmasi", n
    ):
        return "CLINIC"
    if amenity == "student_accommodation" or re.search(r"^kolej kediaman|^kolej ", n):
        return "RESIDENCE"
    if leisure in ("pitch", "sports_centre", "sports_hall", "stadium", "swimming_pool", "track") or re.search(
        r"gelanggang|sukan|stadium|jimnasium|kolam renang|arena", n
    ):
        return "SPORTS"
    if building == "roof" or amenity == "shelter" or re.search(r"anjung|gazebo|wakaf", n):
        return "SHADE"
    if "shop" in tags or amenity in ("atm", "bank", "post_office") or re.search(r"\bbank\b|kedai|koperasi|fotostat", n):
        return "SHOP"
    if leisure in ("park", "garden", "nature_reserve") or tags.get("natural") == "water" or "tourism" in tags or re.search(
        r"tasik|taman|rimba|muzium|balai cerap", n
    ):
        return "OUTDOORS"
    if re.search(r"dewan|auditorium|panggung|pawagam", n) or amenity in ("theatre", "conference_centre", "events_venue"):
        return "HALL"
    if re.search(r"canseleri|pentadbiran|bendahari|pendaftar|keselamatan|pejabat|canselori", n) or "office" in tags and (
        tags["office"] not in ("research",)
    ):
        return "OFFICE"
    if amenity in ("college", "university", "research_institute", "school", "kindergarten") or "office" in tags or (
        building in ("university", "college", "school")
    ) or re.search(r"fakulti|faculty|akademi|institut|pusat|jabatan|makmal|bangunan", n):
        return "FACULTY"
    return None


def main(source, target):
    with open(source, encoding="utf8") as f:
        elements = json.load(f)["elements"]

    found = []
    for e in elements:
        tags = e["tags"]
        spot = e.get("center") or e
        if "lat" not in spot:
            continue
        point = (spot["lat"], spot["lon"])
        is_bus_stop = tags.get("highway") == "bus_stop"
        if not inside(*point) or (not is_bus_stop and any(k in tags for k in SKIP_TAGS)):
            continue
        name = CODE_PREFIX.sub("", tags["name"]).replace("Falkulti", "Fakulti").strip()
        if len(name) < 3 or SKIP_NAMES.search(name):
            continue
        kind = category(name, tags)
        if kind:
            found.append((name, kind, point))

    # Repeats such as bus stops mapped twice, or one building tagged two ways.
    kept = []
    for name, kind, point in sorted(found, key=lambda p: (p[0].lower(), p[2])):
        if not any(k[0].lower() == name.lower() and metres(k[2], point) < 120 for k in kept):
            kept.append((name, kind, point))

    # Places that share a name, like "Surau", get the nearest landmark so each one is unique.
    landmarks = [k for k in kept if k[1] in ("FACULTY", "RESIDENCE", "LIBRARY") and "bangunan" not in k[0].lower()]
    names = [k[0].lower() for k in kept]
    used, lines = set(), []
    for name, kind, point in kept:
        label = name
        if names.count(name.lower()) > 1:
            near = min((l for l in landmarks if l[0].lower() != name.lower()), key=lambda l: metres(l[2], point))
            label = f"{name} ({near[0]})"
        base, count = label, 1
        while label.lower() in used:
            count += 1
            label = f"{base} {count}"
        used.add(label.lower())
        text = label.replace("\\", "").replace('"', "").replace("$", "")
        if kind == "BUS" and not text.lower().startswith("bus"):
            text = f"Bus stop: {text}"
        lines.append(f'    Place("{text}", PlaceType.{kind}, {round(point[0], 5)}, {round(point[1], 5)}),')

    with open(target, "w", encoding="utf8", newline="\n") as f:
        f.write(
            "package com.um.coolspot.data\n\n"
            "// Generated by tools/build_places.py from OpenStreetMap. Don't edit by hand.\n"
            "val mappedPlaces = listOf(\n" + "\n".join(lines).rstrip(",") + "\n)\n"
        )
    counts = {}
    for _, kind, _ in kept:
        counts[kind] = counts.get(kind, 0) + 1
    print(len(kept), counts)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
