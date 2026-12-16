"""Reproduce the signing identity from an owner-generated random secret.
Keep derivation, certificate fields and deterministic signature stable across releases.
"""
from datetime import datetime, timezone
import os
import sys
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.kdf.hkdf import HKDF


def identity(seed):
    if not 48 <= len(seed) <= 256 or not seed.isascii() or not seed.isprintable() or len(set(seed)) < 12:
        raise ValueError('Use 48–256 random printable ASCII characters from a password manager')
    curve = ec.SECP256R1()
    material = HKDF(algorithm=hashes.SHA512(), length=64, salt=b'gulp-tech/AI',
                    info=b'tech.gulp.nova.stable/signing/v1').derive(seed.encode('ascii'))
    scalar = 1 + int.from_bytes(material, 'big') % (curve.group_order - 1)
    key = ec.derive_private_key(scalar, curve)
    name = x509.Name([x509.NameAttribute(x509.NameOID.COMMON_NAME, 'NovaAI')])
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
            .public_key(key.public_key()).serial_number(1)
            .not_valid_before(datetime(2025, 1, 1, tzinfo=timezone.utc))
            .not_valid_after(datetime(2099, 1, 1, tzinfo=timezone.utc))
            .sign(key, hashes.SHA256(), ecdsa_deterministic=True))
    return key, cert


if __name__ == '__main__':
    os.umask(0o077)
    private, certificate = identity(os.environ.pop('NOVA_SIGNING_SEED').strip())
    with open(os.path.join(sys.argv[1], 'key.der'), 'xb') as out:
        out.write(private.private_bytes(serialization.Encoding.DER,
                  serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
    with open(os.path.join(sys.argv[1], 'cert.der'), 'xb') as out:
        out.write(certificate.public_bytes(serialization.Encoding.DER))
