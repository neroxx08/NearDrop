"""Device identity: a self-signed TLS certificate for AirDrop's HTTPS peers.

Adapted from MultiDrop (GPL-3.0). `cryptography` is used when installed;
otherwise the `openssl` command generates the certificate, so Linux setups
with only the Python standard library still work.
"""

from __future__ import annotations

import os
import shutil
import subprocess
import tempfile
from dataclasses import dataclass
from pathlib import Path

from .common import TransferError

CERT_DAYS = 365 * 20
COMMON_NAME = "NearDrop"


@dataclass
class Identity:
    cert_path: Path
    key_path: Path

    def server_ssl_context(self):
        import ssl
        ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ctx.load_cert_chain(self.cert_path, self.key_path)
        return ctx

    def client_ssl_context(self):
        """Presents our certificate to servers; AirDrop peers use self-signed certs."""
        import ssl
        ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
        ctx.check_hostname = False
        ctx.verify_mode = ssl.CERT_NONE
        ctx.load_cert_chain(self.cert_path, self.key_path)
        return ctx


def ensure_identity(state_dir) -> Identity:
    state_dir = Path(state_dir)
    state_dir.mkdir(parents=True, exist_ok=True)
    cert_path = state_dir / "cert.pem"
    key_path = state_dir / "key.pem"
    if not (cert_path.exists() and key_path.exists()):
        _generate(cert_path, key_path)
    return Identity(cert_path, key_path)


def _generate(cert_path: Path, key_path: Path) -> None:
    try:
        _generate_with_cryptography(cert_path, key_path)
        return
    except ImportError:
        pass
    _generate_with_openssl(cert_path, key_path)


def _generate_with_cryptography(cert_path: Path, key_path: Path) -> None:
    import datetime
    from cryptography import x509
    from cryptography.hazmat.primitives import hashes, serialization
    from cryptography.hazmat.primitives.asymmetric import rsa
    from cryptography.x509.oid import NameOID

    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, COMMON_NAME)])
    now = datetime.datetime.now(datetime.timezone.utc)
    cert = (
        x509.CertificateBuilder()
        .subject_name(name)
        .issuer_name(name)
        .public_key(key.public_key())
        .serial_number(x509.random_serial_number())
        .not_valid_before(now - datetime.timedelta(days=1))
        .not_valid_after(now + datetime.timedelta(days=CERT_DAYS))
        .sign(key, hashes.SHA256())
    )
    key_bytes = key.private_bytes(
        serialization.Encoding.PEM,
        serialization.PrivateFormat.PKCS8,
        serialization.NoEncryption(),
    )
    with open(key_path, "wb", opener=lambda p, f: os.open(p, f, 0o600)) as f:
        f.write(key_bytes)
    cert_path.write_bytes(cert.public_bytes(serialization.Encoding.PEM))


def _generate_with_openssl(cert_path: Path, key_path: Path) -> None:
    exe = shutil.which("openssl")
    if not exe:
        raise TransferError(
            "AirDrop needs a TLS certificate: install python3-cryptography or openssl")
    state_dir = cert_path.parent
    tmp_key = tmp_cert = None
    try:
        fd, tmp_key = tempfile.mkstemp(prefix=".key-", dir=state_dir)
        os.close(fd)
        fd, tmp_cert = tempfile.mkstemp(prefix=".cert-", dir=state_dir)
        os.close(fd)
        try:
            proc = subprocess.run(
                [exe, "req", "-x509", "-newkey", "rsa:2048", "-nodes",
                 "-keyout", tmp_key, "-out", tmp_cert, "-days", str(CERT_DAYS),
                 "-subj", f"/CN={COMMON_NAME}"],
                stdout=subprocess.DEVNULL, stderr=subprocess.PIPE, timeout=60,
            )
        except (OSError, subprocess.SubprocessError) as exc:
            raise TransferError(f"could not generate the TLS certificate: {exc}") from exc
        if proc.returncode != 0 or os.path.getsize(tmp_cert) == 0:
            detail = proc.stderr.decode("utf-8", "replace").strip().splitlines()
            raise TransferError("could not generate the TLS certificate with openssl"
                                + (f": {detail[-1]}" if detail else ""))
        os.chmod(tmp_key, 0o600)
        os.replace(tmp_key, key_path)
        tmp_key = None
        os.replace(tmp_cert, cert_path)
        tmp_cert = None
    finally:
        for leftover in (tmp_key, tmp_cert):
            if leftover:
                try:
                    os.unlink(leftover)
                except OSError:
                    pass


__all__ = ["Identity", "ensure_identity"]
