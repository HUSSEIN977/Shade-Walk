"""Builds app/src/main/assets/walkways.json from an OpenStreetMap Overpass export.

Usage: python build_walkways.py overpass_export.json ../app/src/main/assets/walkways.json

Overpass query (north edge raised to 3.136 to reach the northern colleges and API academy):
[out:json];way["highway"~"^(footway|path|steps|pedestrian|corridor|cycleway|living_street|
residential|service|unclassified|tertiary|secondary|track)$"]
(3.112,101.645,3.136,101.664);out geom;

Map data (c) OpenStreetMap contributors, ODbL.
"""
import json
import sys

COVERED, PATH, STEPS, ROAD = 0, 1, 2, 3
FOOT_TYPES = {"footway", "path", "pedestrian", "corridor", "cycleway"}


def kind_of(tags):
    highway = tags["highway"]
    if (
        tags.get("covered") == "yes"
        or tags.get("indoor") in ("yes", "corridor")
        or tags.get("tunnel") == "building_passage"
        or highway == "corridor"
    ):
        return COVERED
    if highway == "steps":
        return STEPS
    return PATH if highway in FOOT_TYPES else ROAD


def walkable(tags):
    return tags.get("foot") != "no" and tags.get("access") not in ("private", "no")


def main(source, target):
    with open(source, encoding="utf8") as f:
        elements = json.load(f)["elements"]

    points, ways, links = {}, [], {}
    for element in elements:
        tags = element.get("tags", {})
        if not walkable(tags):
            continue
        for node, point in zip(element["nodes"], element["geometry"]):
            points[node] = (point["lat"], point["lon"])
        ways.append((kind_of(tags), element["nodes"]))
        for a, b in zip(element["nodes"], element["nodes"][1:]):
            links.setdefault(a, set()).add(b)
            links.setdefault(b, set()).add(a)

    # Keep only the largest connected network, so every route can finish.
    unseen, largest = set(links), set()
    while unseen:
        stack, group = [unseen.pop()], set()
        while stack:
            node = stack.pop()
            group.add(node)
            for other in links[node] & unseen:
                unseen.remove(other)
                stack.append(other)
        if len(group) > len(largest):
            largest = group

    index = {node: i for i, node in enumerate(sorted(largest))}
    output = {
        "lat": [round(points[n][0] * 1e6) for n in sorted(largest)],
        "lon": [round(points[n][1] * 1e6) for n in sorted(largest)],
        "ways": [],
    }
    for kind, nodes in ways:
        kept = [index[n] for n in nodes if n in index]
        if len(kept) > 1:
            output["ways"].append([kind] + kept)

    with open(target, "w", encoding="utf8") as f:
        json.dump(output, f, separators=(",", ":"))
    print(len(index), "nodes,", len(output["ways"]), "ways")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
