# IlegalStack

Plugin anti-dupe dan anti-exploit Minecraft oleh KingBrezz, beserta wiki-nya.

| Folder | Isi |
|---|---|
| `base/` | Jar asli 1.0.0 (hanya bytecode, **source Java aslinya tidak ada**) |
| `common/` | Source perbaikan, alat patch, dan tes (dipakai Legacy dan Modern) |
| `legacy/` | `plugin.yml` dan manifest untuk Minecraft 1.8–1.19 |
| `modern/` | `plugin.yml` dan manifest untuk Minecraft 1.20–26.4 |
| `web/` | Wiki (GitHub Pages) |
| `dist/` | Jar hasil build |

## Build
Butuh JDK 21: `bash build.sh && bash test.sh`

## Pasang di GitHub
1. Upload semua isi folder ini ke branch `main`, termasuk `.github`.
2. Settings → Pages → Source: **GitHub Actions**.

## Update
1. Ubah kode di `common/`, lalu `python3 bump.py 1.3.0`.
2. Perbarui link download di `web/index.html`, lalu commit dan push. Wiki otomatis ter-deploy.
3. Rilis jar: `git tag v1.3.0 && git push origin v1.3.0`.

## Status uji
Lolos verifikasi bytecode dan simulasi. **Belum diuji di server Minecraft asli.**
