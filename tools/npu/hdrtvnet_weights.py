"""Export xiaom233/HDRTVNet-plus Ensemble_AGCM_LE.pth into QNN FP16 HWIO binary weights."""
import sys
from pathlib import Path
import numpy as np
import torch


def write_conv(f, sd, prefix, expected_shape, bias_add=0.0):
    w = sd[f"{prefix}.weight"]
    b = sd[f"{prefix}.bias"]
    actual = tuple(w.shape)
    if actual != expected_shape:
        raise ValueError(f"{prefix}.weight expected {expected_shape}, got {actual}")
    if w.ndim == 2:
        hwio = w.t().contiguous().unsqueeze(0).unsqueeze(0)
    elif w.ndim == 4:
        hwio = w.permute(2, 3, 1, 0).contiguous()
    else:
        raise ValueError(f"Unsupported rank {w.ndim} for {prefix}")
    f.write(hwio.detach().cpu().numpy().astype("<f2").tobytes())
    b_np = b.detach().cpu().numpy().astype(np.float32) + bias_add
    f.write(b_np.astype("<f2").tobytes())


def write_in(f, sd, prefix, channels):
    w = sd[f"{prefix}.weight"]
    b = sd[f"{prefix}.bias"]
    if tuple(w.shape) != (channels,) or tuple(b.shape) != (channels,):
        raise ValueError(f"{prefix} expected ({channels},), got {tuple(w.shape)}")
    f.write(w.detach().cpu().numpy().astype("<f2").tobytes())
    f.write(b.detach().cpu().numpy().astype("<f2").tobytes())


def write_sft(f, sd, prefix, nf=32):
    half = nf // 2
    write_conv(f, sd, f"{prefix}.SFT_scale_conv0", (half, half, 1, 1))
    # Bake +1 into SFT_scale_conv1 bias so SFT is x * scale + shift
    write_conv(f, sd, f"{prefix}.SFT_scale_conv1", (nf, half, 1, 1), bias_add=1.0)
    write_conv(f, sd, f"{prefix}.SFT_shift_conv0", (half, half, 1, 1))
    write_conv(f, sd, f"{prefix}.SFT_shift_conv1", (nf, half, 1, 1))


def write_res_sft(f, sd, prefix, nf=32):
    write_sft(f, sd, f"{prefix}.sft1", nf)
    write_conv(f, sd, f"{prefix}.conv1", (nf, nf, 3, 3))
    write_sft(f, sd, f"{prefix}.sft2", nf)
    write_conv(f, sd, f"{prefix}.conv2", (nf, nf, 3, 3))


def main():
    if len(sys.argv) != 3:
        raise SystemExit("Usage: hdrtvnet_weights.py <Ensemble_AGCM_LE.pth> <out.fp16>")
    ckpt_path, out_path = Path(sys.argv[1]), Path(sys.argv[2])
    sd = torch.load(ckpt_path, map_location="cpu", weights_only=True)

    with out_path.open("wb") as f:
        # 1. AGCM.classifier (Color_Condition)
        cb_specs = [
            (0, 3, 16, 3),
            (4, 16, 32, 7),
            (8, 32, 64, 11),
            (12, 64, 128, 15),
            (16, 128, 128, None),
        ]
        for conv_i, in_c, out_c, in_i in cb_specs:
            write_conv(f, sd, f"AGCM.classifier.model.{conv_i}", (out_c, in_c, 1, 1))
            if in_i is not None:
                write_in(f, sd, f"AGCM.classifier.model.{in_i}", out_c)
        write_conv(f, sd, "AGCM.classifier.model.20", (6, 128, 1, 1))

        # 2. AGCM condition linear layers (bake +1 into scale biases)
        write_conv(f, sd, "AGCM.cond_scale_first", (64, 6), bias_add=1.0)
        write_conv(f, sd, "AGCM.cond_shift_first", (64, 6))
        write_conv(f, sd, "AGCM.cond_scale_HR", (64, 6), bias_add=1.0)
        write_conv(f, sd, "AGCM.cond_shift_HR", (64, 6))
        write_conv(f, sd, "AGCM.cond_scale_last", (3, 6), bias_add=1.0)
        write_conv(f, sd, "AGCM.cond_shift_last", (3, 6))

        # 3. AGCM pointwise MLP
        write_conv(f, sd, "AGCM.conv_first", (64, 3, 1, 1))
        write_conv(f, sd, "AGCM.HRconv", (64, 64, 1, 1))
        write_conv(f, sd, "AGCM.conv_last", (3, 64, 1, 1))

        # 4. LE (HDRUNet3T1, nf=32) condition extractors
        write_conv(f, sd, "LE.cond_first.0", (64, 3, 3, 3))
        write_conv(f, sd, "LE.cond_first.2", (64, 64, 1, 1))
        write_conv(f, sd, "LE.cond_first.4", (64, 64, 1, 1))

        write_conv(f, sd, "LE.CondNet1.0", (64, 64, 1, 1))
        write_conv(f, sd, "LE.CondNet1.2", (64, 64, 1, 1))
        write_conv(f, sd, "LE.CondNet1.4", (16, 64, 1, 1))

        write_conv(f, sd, "LE.CondNet2.0", (64, 64, 3, 3))
        write_conv(f, sd, "LE.CondNet2.2", (64, 64, 1, 1))
        write_conv(f, sd, "LE.CondNet2.4", (16, 64, 1, 1))

        write_conv(f, sd, "LE.CondNet3.0", (64, 64, 3, 3))
        write_conv(f, sd, "LE.CondNet3.2", (64, 64, 3, 3))
        write_conv(f, sd, "LE.CondNet3.4", (16, 64, 1, 1))

        write_conv(f, sd, "LE.CondNet4.0", (64, 64, 3, 3))
        write_conv(f, sd, "LE.CondNet4.2", (64, 64, 3, 3))
        write_conv(f, sd, "LE.CondNet4.4", (16, 64, 3, 3))

        # 5. LE UNet trunk
        nf = 32
        write_conv(f, sd, "LE.conv_first", (nf, 3, 3, 3))
        write_sft(f, sd, "LE.SFT_layer1", nf)
        write_conv(f, sd, "LE.HR_conv1", (nf, nf, 3, 3))

        write_conv(f, sd, "LE.down_conv1", (nf, nf, 3, 3))
        write_res_sft(f, sd, "LE.recon_trunk1.0", nf)

        write_conv(f, sd, "LE.down_conv2", (nf, nf, 3, 3))
        write_res_sft(f, sd, "LE.recon_trunk2.0", nf)

        write_conv(f, sd, "LE.down_conv3", (nf, nf, 3, 3))
        for i in range(4):
            write_res_sft(f, sd, f"LE.recon_trunk3.{i}", nf)

        write_conv(f, sd, "LE.up_conv1.0", (nf * 4, nf, 3, 3))
        write_res_sft(f, sd, "LE.recon_trunk4.0", nf)

        write_conv(f, sd, "LE.up_conv2.0", (nf * 4, nf, 3, 3))
        write_res_sft(f, sd, "LE.recon_trunk5.0", nf)

        write_conv(f, sd, "LE.up_conv3.0", (nf * 4, nf, 3, 3))
        write_sft(f, sd, "LE.SFT_layer2", nf)
        write_conv(f, sd, "LE.HR_conv2", (nf, nf, 3, 3))
        write_conv(f, sd, "LE.conv_last", (3, nf, 3, 3))

    print(f"Exported {out_path} ({out_path.stat().st_size} B)")


if __name__ == "__main__":
    main()
