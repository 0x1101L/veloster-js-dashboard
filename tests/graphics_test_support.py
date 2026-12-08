"""Use the same Java2D platform shims as the Studio."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "studio"))
from graphics_support import GRAPHICS
