#!/usr/bin/env python3
"""Fetch Kai's pinned model stack on the GitHub runner; fail closed on any missing asset."""
import os
import sys
from pathlib import Path
from huggingface_hub import HfApi, hf_hub_download

OUT = Path("app/src/main/assets/models")
OUT.mkdir(parents=True, exist_ok=True)
TOKEN = os.environ.get("HF_TOKEN") or None
API = HfApi(token=TOKEN)

def fetch(repo: str, filename: str, target_name: str) -> None:
    path = Path(hf_hub_download(repo_id=repo, filename=filename,
                                token=TOKEN, local_dir=OUT))
    if not path.is_file() or path.stat().st_size <= 0:
        raise RuntimeError(f"Download returned an empty/missing file: {repo}/{filename}")
    target = OUT / target_name
    if path.resolve() != target.resolve():
        target.write_bytes(path.read_bytes())
    print(f"FETCHED {repo}/{filename} -> {target} ({target.stat().st_size:,} bytes)")

def main() -> None:
    fetch("tensorblock/SmolLM2-135M-Instruct-GGUF",
          "SmolLM2-135M-Instruct-Q2_K.gguf", "smollm2-135m.gguf")
    fetch("litert-community/MobileNet-v3-small",
          "mobilenet_v3_small.tflite", "mobilenet_v3_small.tflite")
    fetch("onnx-community/silero-vad",
          "onnx/model_int8.onnx", "silero_vad.onnx")

    # Do not substitute a different detector if the published repo changes.
    yolo_repo = "STMicroelectronics/yolov2t"
    siblings = API.model_info(yolo_repo, files_metadata=False).siblings
    candidates = [s.rfilename for s in siblings if s.rfilename.lower().endswith(".tflite")]
    if len(candidates) != 1:
        raise RuntimeError(f"Expected exactly one TFLite export in {yolo_repo}; found {candidates}")
    fetch(yolo_repo, candidates[0], "tiny_yolo_quant.tflite")

    # Cortana es-MX is gated: HF_TOKEN must have accepted access.
    voice_repo = "HirCoir/piper-voice-es_MX-Cortana-CE-Legacy"
    fetch(voice_repo, "es_MX-cortana-19669-epoch-high.onnx",
          "es_MX-cortana-19669-epoch-high.onnx")
    fetch(voice_repo, "es_MX-cortana-19669-epoch-high.onnx.json",
          "es_MX-cortana-19669-epoch-high.onnx.json")

    required = ["smollm2-135m.gguf", "mobilenet_v3_small.tflite",
      "tiny_yolo_quant.tflite", "silero_vad.onnx",
      "es_MX-cortana-19669-epoch-high.onnx",
      "es_MX-cortana-19669-epoch-high.onnx.json"]
    for name in required:
        p = OUT / name
        if not p.is_file() or p.stat().st_size == 0:
            raise RuntimeError(f"Required model asset failed final validation: {p}")
    print("All six requested model/voice assets downloaded and validated.")

if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"FATAL: Kai model bundle incomplete: {exc}", file=sys.stderr)
        raise
