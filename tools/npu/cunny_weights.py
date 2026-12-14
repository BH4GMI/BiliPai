"""Export the bundled LGPL CuNNy 2x8 GLSL constants as FP16 HWIO tensors."""
import re
import struct
import sys
from pathlib import Path

assets = Path(__file__).resolve().parents[2] / "app/src/main/assets/upscale"
with Path(sys.argv[1]).open("wb") as output:
    for layer, (inputs, outputs) in enumerate([(1, 8), (8, 8), (8, 8), (8, 4)]):
        shader = (assets / f"cunny{layer}.comp").read_text(encoding="utf-8")
        weights = [None] * (9 * inputs * outputs)
        bias = [None] * outputs
        for dest, values, group, y, x in re.findall(
            r"r(\d) \+= [VM]4\(([^)]+)\)(?: \* s(\d)_(\d)_(\d))?;", shader
        ):
            for index, value in enumerate(map(float, values.split(","))):
                channel = int(dest) * 4 + index % 4
                if not group:
                    bias[channel] = value
                else:
                    source = int(group) * 4 + index // 4
                    offset = ((int(y) * 3 + int(x)) * inputs + source) * outputs
                    weights[offset + channel] = value
        data = weights + bias
        if None in data:
            raise ValueError(f"Incomplete CuNNy layer {layer}")
        output.write(struct.pack(f"<{len(data)}e", *data))
