# Style Star — ဝတ်စုံလဲ ဂိမ်း (Dress-up Game)

Realistic full-body standing characters (2 female + 2 male), each with 4 outfits
including shoes and hats. Hair style, makeup, skin tone and body proportions vary
by character/outfit. Burmese UI, random look, save favourites, download picture.

- Web app: `index.html` + `assets/` (images stored as `assets-b64/*.b64` in git,
  decoded by the workflow into the APK; decode locally to run the web version)
- Android: WebView wrapper, applicationId `com.dressup.style`, stable signing key
  (`keystore.b64` — note: anyone who can read this repo could sign as the app;
  move to GitHub Secrets for a public release)
- APK build: paste `WORKFLOW-PASTE.yml` into `.github/workflows/build-apk.yml`
  on the `dressup-game` branch (Muse cannot write workflow files), then push or
  run the workflow manually. Release tag: `style-star-v1.0.<run_number>`.

Build retry: launcher icon fixed for pre-API26.
