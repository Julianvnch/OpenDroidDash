#!/usr/bin/env python3
"""Draws the OpenDroidDash app icons as SVG. Usage: icons.py FOLDER name …"""
import math
import pathlib
import sys

SIZE = 192


def shape():
    """Rechteck mit weich einlaufenden Ecken wie bei iOS; dieselbe Form schneidet AppIcons aus."""
    m, r = 3, (SIZE - 6) * .2237
    e = SIZE - m
    # Abstand der Kurvenpunkte von der Ecke in Vielfachen des Radius
    a, b, c, d = 1.528665 * r, 1.08849 * r, .86841 * r, .63149 * r
    f, g, h = .37282 * r, .16906 * r, .07491 * r

    def corner(x, y, dx, dy, swap):
        """Eine Ecke; dx/dy zeigen ins Innere, swap: Kurve kommt von der waagerechten Kante."""
        def at(along, across):
            return f"{x + dx * along:.2f} {y + dy * across:.2f}" if swap else f"{x + dx * across:.2f} {y + dy * along:.2f}"
        return (f"L{at(a, 0)}C{at(b, 0)} {at(c, 0)} {at(d, h)}"
                f"C{at(f, g)} {at(g, f)} {at(h, d)}C{at(0, c)} {at(0, b)} {at(0, a)}")
    path = corner(e, m, -1, 1, True) + corner(e, e, -1, -1, False) + corner(m, e, 1, -1, True) + corner(m, m, 1, 1, False)
    return "M" + path[1:] + "Z"


LINE = 'fill="none" stroke="#fff" stroke-linecap="round" stroke-linejoin="round"'
GEAR = "".join(f'<rect x="-1.55" y="-9.3" width="3.1" height="4" rx=".9" transform="rotate({a})"/>' for a in range(0, 360, 45))
# Zeichen im Raster -12 … 12
ICONS = {
    "carplay": ("#5fe07f", "#20b34b", f'<circle r="7.6" {LINE} stroke-width="1.9"/><path d="M-2.4 -3.9v7.800l6.300 -3.900z" fill="#fff" stroke="#fff" stroke-width=".8" stroke-linejoin="round"/>'),
    "phone": ("#6be785", "#1fb648", '<path fill="#fff" d="M-4.900 -7.800C-4.200 -8.300 -3.300 -8.100 -2.900 -7.400L-1.200 -4.500C-.8 -3.800 -1 -3 -1.600 -2.500L-2.700 -1.600C-1.700 .6 -.3 2 1.700 2.900L2.700 1.700C3.200 1.100 4 1 4.700 1.400L7.500 3.100C8.200 3.500 8.400 4.400 7.900 5.100C6.800 6.900 5.200 8 3.200 7.600C-2.500 6.300 -6.800 1.800 -7.700 -3.500C-8 -5.300 -6.700 -6.800 -4.900 -7.800Z"/>'),
    "music": ("#ff6a80", "#f0183f", '<path fill="#fff" d="M-3.400 -5.800Q-3.400 -6.700 -2.500 -6.900L5.600 -8.500Q6.700 -8.700 6.700 -7.600V4Q6.700 6.700 3.900 7.100Q1.300 7.300 1.300 5.200Q1.300 3.200 3.600 2.800Q4.900 2.600 4.900 1.500V-3.900L-1.600 -2.600V5.700Q-1.600 8.300 -4.400 8.700Q-7 8.900 -7 6.800Q-7 4.800 -4.700 4.400Q-3.400 4.200 -3.400 3.100Z"/>'),
    "radio": ("#3fd6c6", "#0a8b9b", f'<path d="M-4.800 -4.600L5.600 -8.800" {LINE} stroke-width="1.500"/><path fill="#fff" fill-rule="evenodd" d="M-6.500 -4.900H6.500Q8.800 -4.900 8.800 -2.600V5.500Q8.800 7.800 6.500 7.800H-6.500Q-8.800 7.800 -8.800 5.500V-2.600Q-8.800 -4.900 -6.500 -4.900ZM-3.700 -1.900A3.350 3.350 0 0 0 -3.700 4.800A3.350 3.350 0 0 0 -3.700 -1.900ZM2.100 -2.200Q1.300 -2.200 1.300 -1.400V-.6Q1.300 .2 2.100 .2H5.700Q6.500 .2 6.500 -.6V-1.400Q6.500 -2.200 5.700 -2.200ZM2.600 2.500A1.150 1.150 0 0 0 2.600 4.800A1.150 1.150 0 0 0 2.600 2.500ZM5.400 2.500A1.150 1.150 0 0 0 5.400 4.800A1.150 1.150 0 0 0 5.400 2.500Z"/><circle cx="-3.700" cy="1.450" r="1.500" fill="#fff"/>'),
    "calendar": ("#ff7a7f", "#e5233d", '<path fill="#fff" fill-rule="evenodd" d="M-5.600 -6.800H5.600Q8 -6.800 8 -4.400V5.600Q8 8 5.600 8H-5.600Q-8 8 -8 5.600V-4.400Q-8 -6.800 -5.600 -6.800ZM-6.200 -2.400V5.400Q-6.200 6.200 -5.400 6.200H5.400Q6.200 6.200 6.200 5.400V-2.400Z"/><path d="M-3.900 -8.300V-6M3.900 -8.300V-6" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round"/><g fill="#fff"><rect x="-4.500" y="-.7" width="2.200" height="2.200" rx=".6"/><rect x="-1.100" y="-.7" width="2.200" height="2.200" rx=".6"/><rect x="2.300" y="-.7" width="2.200" height="2.200" rx=".6"/><rect x="-4.500" y="2.600" width="2.200" height="2.200" rx=".6"/><rect x="-1.100" y="2.600" width="2.200" height="2.200" rx=".6"/></g>'),
    "camera": ("#8d929e", "#4d515c", '<path fill="#fff" fill-rule="evenodd" d="M-2.600 -6.700H2.600Q3.500 -6.700 4 -5.900L4.900 -4.500H6.600Q8.900 -4.500 8.900 -2.200V4.500Q8.900 6.800 6.600 6.800H-6.600Q-8.900 6.800 -8.900 4.500V-2.200Q-8.900 -4.500 -6.600 -4.500H-4.900L-4 -5.900Q-3.500 -6.700 -2.600 -6.700ZM0 -3.100A4.100 4.100 0 0 0 0 5.100A4.100 4.100 0 0 0 0 -3.100Z"/><circle cy="1" r="2.500" fill="#fff"/>'),
    "clock": ("#4a4e59", "#1f2127", f'<circle r="8.300" fill="#fff"/><path d="M0 -5.200V0L3.500 2.100" fill="none" stroke="#24262d" stroke-width="1.600" stroke-linecap="round" stroke-linejoin="round"/>'),
    "contacts": ("#8fa3c4", "#4c5f85", '<circle cy="-3.700" r="3.900" fill="#fff"/><path fill="#fff" d="M0 1.500C4.700 1.500 7.700 4 7.700 6.600Q7.700 7.900 6.400 7.900H-6.400Q-7.700 7.900 -7.700 6.600C-7.700 4 -4.700 1.500 0 1.500Z"/>'),
    "files": ("#5cc4ff", "#1583ee", '<path fill="#fff" d="M-6.500 -6.500H-2.500Q-1.700 -6.500 -1.200 -5.900L-.2 -4.600H6.500Q8.500 -4.600 8.500 -2.600H-8.500V-4.500Q-8.500 -6.500 -6.500 -6.500Z"/><path fill="#fff" d="M-8.500 -1.500H8.500V4.700Q8.500 6.700 6.500 6.700H-6.500Q-8.500 6.700 -8.500 4.700Z"/>'),
    "gallery": ("#ff7fc0", "#a33df0", '<path fill="#fff" fill-rule="evenodd" d="M-6.300 -7H6.300Q8.700 -7 8.700 -4.600V4.600Q8.700 7 6.300 7H-6.300Q-8.700 7 -8.700 4.600V-4.600Q-8.700 -7 -6.300 -7ZM-3.900 -4.400A1.700 1.700 0 0 0 -3.900 -1A1.700 1.700 0 0 0 -3.900 -4.400ZM-6.900 4.300Q-6.900 5.200 -6 5.200H6Q6.900 5.200 6.900 4.300V2.700L3.200 -1.400Q2.600 -2 2 -1.400L-1.900 2.900L-3.700 1.300Q-4.300 .8 -4.900 1.300L-6.900 3.200Z"/>'),
    "messages": ("#6be785", "#1fb648", '<path fill="#fff" d="M0 -7.400C5 -7.400 8.800 -4.400 8.800 -.5C8.800 3.400 5 6.400 0 6.400C-.9 6.400 -1.800 6.300 -2.600 6.100C-3.800 7.200 -5.500 7.900 -7.200 7.900C-7.700 7.900 -7.800 7.400 -7.500 7.100C-6.700 6.300 -6.100 5.300 -6 4.500C-7.800 3.300 -8.800 1.500 -8.800 -.5C-8.800 -4.400 -5 -7.400 0 -7.400Z"/>'),
    "calculator": ("#4a4e59", "#1f2127", '<path fill="#fff" fill-rule="evenodd" d="M-4.300 -8.500H4.300Q6.600 -8.500 6.600 -6.200V6.200Q6.600 8.500 4.300 8.500H-4.300Q-6.600 8.500 -6.600 6.200V-6.200Q-6.600 -8.500 -4.300 -8.500ZM-3.900 -6.200Q-4.500 -6.200 -4.500 -5.600V-3.600Q-4.500 -3 -3.900 -3H3.900Q4.500 -3 4.500 -3.600V-5.600Q4.500 -6.200 3.900 -6.200Z"/><g fill="#2b2d35">' + "".join(f'<circle cx="{x}" cy="{y}" r="1.100"/>' for x in (-3.4, 0, 3.4) for y in (-.5, 2.7, 5.9)) + '</g>'),
    "browser": ("#56bbff", "#0b67f5", f'<g {LINE} stroke-width="1.500"><circle r="7.900"/><ellipse rx="3.500" ry="7.900"/><path d="M-7.900 0H7.900M-6.900 -3.900H6.900M-6.900 3.900H6.900"/></g>'),
    "mail": ("#56bbff", "#0b67f5", '<path fill="#fff" d="M-8.700 -4.500Q-8.700 -6.300 -6.900 -6.300H6.900Q8.700 -6.300 8.700 -4.500L.9 .7Q0 1.300 -.9 .7Z"/><path fill="#fff" d="M-8.700 -2.600L-1.600 2.200Q0 3.200 1.600 2.200L8.700 -2.600V4.200Q8.700 6.300 6.600 6.300H-6.600Q-8.700 6.300 -8.700 4.200Z"/>'),
    "search": ("#8d929e", "#4d515c", f'<g {LINE} stroke-width="2.300"><circle cx="-1.500" cy="-1.500" r="5.500"/><path d="M2.700 2.700L7.300 7.300"/></g>'),
    "video": ("#a58bff", "#6a3df0", '<path fill="#fff" d="M-7 -5.600H1.900Q4.100 -5.600 4.100 -3.400V3.400Q4.100 5.600 1.900 5.600H-7Q-9.200 5.600 -9.200 3.400V-3.400Q-9.200 -5.600 -7 -5.600ZM5.400 -1.600L8.300 -4Q9.300 -4.700 9.300 -3.500V3.500Q9.300 4.700 8.300 4L5.400 1.600Z"/>'),
    "bluetooth": ("#4d9bff", "#1550e0", f'<path d="M-4.300 -4.200L4.300 4.200L0 8.400V-8.400L4.300 -4.200L-4.300 4.200" {LINE} stroke-width="1.900"/>'),
    "recorder": ("#ff7a7f", "#e5233d", f'<rect x="-2.900" y="-8.500" width="5.800" height="10.600" rx="2.900" fill="#fff"/><path d="M-5.600 -.9A5.600 5.600 0 0 0 5.600 -.9M0 4.800V8.100M-2.800 8.100H2.800" {LINE} stroke-width="1.700"/>'),
    "sound": ("#8f86ff", "#4a3fd6", f'<path d="M-6.600 -1.600V1.600M-3.300 -4.600V4.600M0 -7.600V7.600M3.300 -4.600V4.600M6.600 -1.600V1.600" {LINE} stroke-width="2"/>'),
    "weather": ("#6cc8ff", "#1b86ea", '<circle cx="3.300" cy="-2.700" r="4" fill="#ffe27a"/><path fill="#fff" d="M-4.700 6.700A4 4 0 0 1 -5 -1.250A5 5 0 0 1 4.200 -.2A3.500 3.500 0 0 1 4.600 6.700Z"/>'),
    "navigation": ("#56bbff", "#0b67f5", '<path d="M7.300 -7.700L-8 -1.300Q-8.900 -.8 -7.900 -.4L-1.200 1.200L.4 7.900Q.8 8.900 1.300 8L7.700 -7.300Q7.900 -8 7.300 -7.700Z" fill="#fff"/>'),
    "trips": ("#7d8cff", "#3340cf", f'<path d="M-3.700 6.300H3.100A3.150 3.150 0 0 0 3.100 0H-3.100A3.150 3.150 0 0 1 -3.100 -6.300H3" {LINE} stroke-width="2"/><circle cx="-5.500" cy="6.300" r="2.700" fill="#fff"/><circle cx="5.500" cy="-6.300" r="2.700" fill="#fff"/>'),
    "apps": ("#9a9ea8", "#5a5e69", "".join(f'<rect x="{x}" y="{y}" width="6.600" height="6.600" rx="1.900" fill="#fff"/>' for x in (-7.5, .9) for y in (-7.5, .9))),
    "settings": ("#9a9ea8", "#5a5e69", f'<g fill="#fff">{GEAR}</g><circle r="5.700" {LINE} stroke-width="2.200"/><circle r="1.900" fill="#fff"/>'),
    "manual": ("#7fb0ff", "#2f62d8", f'<path d="M0 -4.600C-2 -6.200 -5 -6.600 -8.300 -6.300V5.400C-5 5.100 -2 5.600 0 7.200C2 5.600 5 5.100 8.300 5.400V-6.300C5 -6.600 2 -6.200 0 -4.600V7.200" {LINE} stroke-width="1.900"/>'),
    "carsettings": ("#8fa3c4", "#4c5f85", f'<path d="M-8 -4H8M-8 4H8" {LINE} stroke-width="1.900"/><circle cx="3" cy="-4" r="3.100" fill="#fff"/><circle cx="-3" cy="4" r="3.100" fill="#fff"/>'),
    "videoin": ("#b18cff", "#6a35d9", f'<rect x="-8.300" y="-7" width="16.600" height="11.400" rx="2.200" {LINE} stroke-width="1.800"/><path d="M-3.500 7.700H3.500M-4 -1.300H3.400M.6 -4.100L3.600 -1.300L.6 1.500" {LINE} stroke-width="1.800"/>'),
    "carinfo": ("#6cc8ff", "#1b6fd6", f'<path d="M-6.600 -1.500L-5.200 -5.700Q-4.800 -6.900 -3.500 -6.900H3.500Q4.800 -6.900 5.200 -5.700L6.600 -1.500" {LINE} stroke-width="1.900"/><path fill="#fff" fill-rule="evenodd" d="M-6.300 -2H6.300Q8.500 -2 8.500 .2V6.600Q8.500 7.600 7.500 7.600H6.300Q5.300 7.600 5.300 6.600V5.600H-5.300V6.600Q-5.300 7.600 -6.300 7.600H-7.500Q-8.500 7.600 -8.500 6.600V.2Q-8.500 -2 -6.300 -2ZM-5.300 .4A1.450 1.450 0 0 0 -5.300 3.300A1.450 1.450 0 0 0 -5.300 .4ZM5.300 .4A1.450 1.450 0 0 0 5.300 3.300A1.450 1.450 0 0 0 5.300 .4Z"/>'),
    "canbus": ("#7d828e", "#42464f", f'<path d="M-7.500 0H7.500M-4.500 0V-4M4.500 0V-4M0 0V4" {LINE} stroke-width="1.800"/><g fill="#fff"><rect x="-7.300" y="-8.200" width="5.600" height="5.200" rx="1.400"/><rect x="1.700" y="-8.200" width="5.600" height="5.200" rx="1.400"/><rect x="-2.800" y="3" width="5.600" height="5.200" rx="1.400"/></g>'),
    "mcu": ("#7d828e", "#42464f", f'<path d="M-3 -8.300V-5M0 -8.300V-5M3 -8.300V-5M-3 8.300V5M0 8.300V5M3 8.300V5M-8.300 -3H-5M-8.300 0H-5M-8.300 3H-5M8.300 -3H5M8.300 0H5M8.300 3H5" {LINE} stroke-width="1.500"/><path fill="#fff" fill-rule="evenodd" d="M-4 -6H4Q6 -6 6 -4V4Q6 6 4 6H-4Q-6 6 -6 4V-4Q-6 -6 -4 -6ZM-2.400 -2.400V2.400H2.400V-2.400Z"/>'),
    "update": ("#7d828e", "#42464f", f'<path d="M0 3.600V-7.600M-4.400 -3.300L0 -7.700L4.400 -3.300M-7.600 3.600V5.800Q-7.600 7.700 -5.700 7.700H5.700Q7.600 7.700 7.600 5.800V3.600" {LINE} stroke-width="2"/>'),
    "screensaver": ("#6f78e8", "#2a2f9c", '<path fill="#fff" d="M-1.300 -8Q-.3 -8.300 -.6 -7.300A7 7 0 0 0 7.300 1.600Q8.400 1.400 8 2.400A8.200 8.200 0 1 1 -1.300 -8Z"/>'),
    "steering": ("#5a5e69", "#2b2e36", f'<circle r="7.700" {LINE} stroke-width="2.200"/><circle r="2.500" fill="#fff"/><path d="M-7 -.8L-2 -.2M7 -.8L2 -.2M0 2V7" {LINE} stroke-width="2.200"/>'),
    "theme": ("#ff7fc0", "#d6337f", '<path fill="#fff" fill-rule="evenodd" d="M0 -8.200A8.200 8.200 0 0 0 0 8.200C1.800 8.200 2.400 6.900 1.800 5.600C1.200 4.200 2.200 3 3.800 3H5.300C7.200 3 8.200 1.800 8.200 0C8.200 -4.700 4.500 -8.200 0 -8.200ZM-4.600 -1A1.350 1.350 0 0 0 -4.600 1.700A1.350 1.350 0 0 0 -4.600 -1ZM-2.700 -5.300A1.350 1.350 0 0 0 -2.700 -2.600A1.350 1.350 0 0 0 -2.700 -5.300ZM1.800 -5.900A1.350 1.350 0 0 0 1.800 -3.200A1.350 1.350 0 0 0 1.800 -5.900ZM5 -2.700A1.350 1.350 0 0 0 5 0A1.350 1.350 0 0 0 5 -2.700Z"/>'),
    "fuel": ("#9fdc55", "#4a981d", f'<path fill="#fff" fill-rule="evenodd" d="M-5.900 -8.300H-.1Q1.900 -8.300 1.900 -6.300V8.300H-7.900V-6.300Q-7.900 -8.300 -5.900 -8.300ZM-5.700 -6V-1.600H-.3V-6Z"/><path d="M-9.100 8.300H3.100M2 .8H3.300Q4.900 .8 4.900 2.400V4.500Q4.900 6.200 6.500 6.200Q8.100 6.200 8.100 4.500V-3.200L4.900 -6.500" {LINE} stroke-width="1.700"/>'),
    "tyres": ("#4ed08a", "#148a4e", f'<path d="M-4.900 -7.700C-8.400 -3.400 -8.300 1.800 -5.200 5.200H5.200C8.300 1.800 8.400 -3.400 4.900 -7.700M-3.600 5.400V7.800M0 5.400V7.800M3.600 5.400V7.800M0 -5.200V-.6" {LINE} stroke-width="1.900"/><circle cy="2.200" r="1.250" fill="#fff"/>'),
    "roads": ("#ff8296", "#e01c48", f'<path fill="#fff" fill-rule="evenodd" d="M-3.400 -8.300H-1V-5.300H1V-8.300H3.400L7.600 8.300H1V4.800H-1V8.300H-7.600ZM-1 -2.900V2.400H1V-2.900Z"/>'),
    "stopwatch": ("#4a4e59", "#1f2127", f'<circle cy="1.200" r="6.900" {LINE} stroke-width="2"/><path d="M-2 -8.300H2M0 -8V-6M5.300 -5.600L6.300 -6.600M0 1.200L2.900 -1.900" {LINE} stroke-width="2"/>'),
    "info": ("#56bbff", "#0b67f5", f'<circle cy="-5.800" r="1.500" fill="#fff"/><path d="M-1.700 -1.800H.2V6.400M-2.100 6.400H2.500" {LINE} stroke-width="2.200"/>'),
    "home": ("#5a5e69", "#2b2e36", '<path fill="#fff" d="M-1.100 -7.600Q0 -8.500 1.100 -7.600L8 -1.900Q8.700 -1.200 7.900 -.6H6.300V6Q6.300 7.400 4.900 7.400H2V2.600Q2 1.900 1.300 1.900H-1.300Q-2 1.900 -2 2.600V7.400H-4.900Q-6.300 7.400 -6.300 6V-.6H-7.900Q-8.700 -1.200 -8 -1.900Z"/>'),
}

names = sys.argv[2:]
tiles = []
for i, name in enumerate(names):
    top, bottom, sign = ICONS[name]
    tiles.append(f'''<g transform="translate({i * SIZE} 0)"><linearGradient id="f{i}" x2="0" y2="1"><stop stop-color="{top}"/><stop offset="1" stop-color="{bottom}"/></linearGradient>
<path d="{shape()}" fill="url(#f{i})"/><g transform="translate(96 96) scale(6.300)" filter="url(#s)">{sign}</g></g>''')
(pathlib.Path(sys.argv[1]) / "symbole.html").write_text(f'''<!DOCTYPE html><style>*{{margin:0}}svg{{display:block}}</style>
<svg width="{SIZE * len(names)}" height="{SIZE}" xmlns="http://www.w3.org/2000/svg"><filter id="s" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="0" dy=".4" stdDeviation=".5" flood-opacity=".18"/></filter>
''' + "\n".join(tiles) + "</svg>")
