import base64
import hashlib
import json
from pathlib import Path
import struct
import sys
import zlib


def sha(content):
    return hashlib.sha256(content).hexdigest()


def central_directory(data):
    eocd = data.rfind(b"PK\x05\x06", max(0, len(data) - 65557))
    assert eocd >= 0 and eocd + 22 + struct.unpack_from("<H", data, eocd + 20)[0] == len(data)
    return struct.unpack_from("<I", data, eocd + 16)[0]


def common_prefix(left, right):
    low, high = 0, min(len(left), len(right))
    while low < high:
        middle = (low + high + 1) // 2
        if left[:middle] == right[:middle]:
            low = middle
        else:
            high = middle - 1
    return low


def pack(data):
    return base64.b64encode(zlib.compress(data, 9)).decode("ascii")


def unpack(data):
    return zlib.decompress(base64.b64decode(data, validate=True))


def apply(base, patch):
    assert sha(base) == patch["base_sha256"]
    directory = central_directory(base)
    shared = patch["directory_prefix"]
    result = base[:patch["apk_prefix"]] + unpack(patch["before_directory"]) + base[directory:directory + shared] + unpack(patch["after_directory"])
    assert sha(result) == patch["signed_sha256"]
    return result


mode, base_path, input_path, output_path = sys.argv[1:]
base, source, output = Path(base_path).read_bytes(), Path(input_path), Path(output_path)
if mode == "extract":
    signed = source.read_bytes()
    base_dir, signed_dir = central_directory(base), central_directory(signed)
    prefix = common_prefix(base[:base_dir], signed[:signed_dir])
    shared = common_prefix(base[base_dir:], signed[signed_dir:])
    patch = {
        "base_sha256": sha(base),
        "signed_sha256": sha(signed),
        "apk_prefix": prefix,
        "directory_prefix": shared,
        "before_directory": pack(signed[prefix:signed_dir]),
        "after_directory": pack(signed[signed_dir + shared:]),
    }
    assert apply(base, patch) == signed
    output.write_text(json.dumps(patch, indent=2) + "\n")
elif mode == "apply":
    output.write_bytes(apply(base, json.loads(source.read_text())))
else:
    raise ValueError(mode)
