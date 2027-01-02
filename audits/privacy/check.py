"""Compare every numbered section, including paragraph order and dates."""
from pathlib import Path
import html
import json
import re
import xml.etree.ElementTree as ET

md = Path("PRIVACY_POLICY.md").read_text()
kt = Path("app/src/main/java/com/example/ui/components/LegalDocuments.kt").read_text()
web = Path("docs/privacy-policy.html").read_text()
deletion = Path("docs/delete-account.html").read_text()
date = re.search(r"Last updated [^*\n]+", md)[0]
if date not in web or date.removeprefix("Last updated ") not in kt or 'BUNDLED = if (kind == "privacy") 2027010203L else 2027010202L' not in Path("app/src/main/java/com/example/ui/components/PolicyUpdates.kt").read_text():
    raise SystemExit("Privacy dates differ")
expected = re.findall(r"^## (\d+)\. (.+?)\n\n([\s\S]+?)(?=\n\n## |\Z)", md.strip(), re.M)
android = [(num, json.loads(title), json.loads(body)) for num, title, body in
           re.findall(r'number = "(\d+)",\s+mascotId = ".+?",\s+title = (".+?"),\s+body = (".+")',
                      kt.split("private val privacyPolicySections")[1].split("private val termsOfServiceSections")[0])]
def clean(value):
    return html.unescape(re.sub("<[^>]+>", "", value))
pages = [(num, clean(title), "\n\n".join(map(clean, re.findall(r"<p>(.*?)</p>", body))))
         for num, title, body in re.findall(r"<h2><span>(\d+)</span> (.*?)</h2>(.*?)</section>", web, re.S)]
if len(expected) != 11 or android != expected or pages != expected:
    raise SystemExit(f"Privacy text mismatch. Sections md={len(expected)} Android={len(android)} web={len(pages)}")
for phrase in ("Rivals", "90 days", "180 days", "seven days", "support@potatomath.net",
               "cannot confirm", "without a fixed expiry", "Delete cloud account"):
    if phrase not in md or phrase not in clean(deletion):
        raise SystemExit("Check deletion disclosure for " + phrase)
print("Privacy and retention disclosures agree")

manifest = ET.parse("app/src/main/AndroidManifest.xml")
ns = "{http://schemas.android.com/apk/res/android}"
metadata = {tag.get(ns + "name"): tag.get(ns + "value")
            for tag in manifest.findall("application/meta-data")}
for flag in ("firebase_crashlytics_collection_enabled", "firebase_messaging_auto_init_enabled"):
    if metadata.get(flag) != "false":
        raise SystemExit("Privacy review needed for " + flag)
reviewed = {"android.permission." + key for key in (
    "INTERNET", "RECEIVE_BOOT_COMPLETED", "ACCESS_NETWORK_STATE", "VIBRATE", "POST_NOTIFICATIONS")}
for tag in manifest.getroot():
    if tag.tag.startswith("uses-permission") and tag.get(ns + "name") not in reviewed:
        raise SystemExit("Review new permission against Data safety and update the reviewed set")
auth = Path("app/src/main/java/com/example/ui/screens/AuthScreen.kt").read_text()
for label in ("Delete cloud account", "Delete forever"):
    if label not in auth or label not in clean(deletion):
        raise SystemExit("Reconcile deletion instructions with " + label)
print("Privacy defaults, declared permissions and deletion labels checked")

# The owner editor seeds, app fallback and published HTML must agree before release.
source = Path("worker/src/legalPublishing.ts").read_text()
seeds = json.loads(source.split("export const original = ", 1)[1].split(";\ntype Kind", 1)[0])
for kind, slug, filename in (("privacy", "privacy-policy", "PRIVACY_POLICY.md"),
                             ("terms", "terms", "TERMS_OF_SERVICE.md")):
    document = seeds[kind]
    page = Path(f"docs/{slug}.html").read_text()
    markdown = Path(filename).read_text()
    for target in (page, markdown, kt):
        if document["date"] not in target:
            raise SystemExit(f"{kind} date mismatch")
    revision = 2027010203 if kind == "privacy" else 2027010202
    if document["revision"] != revision or f'data-revision="{revision}"' not in page:
        raise SystemExit(f"{kind} revision mismatch")
    wanted = [(f"{i:02}", row["title"], row["body"]) for i, row in enumerate(document["sections"], 1)]
    actual = [(n, clean(t), "\n\n".join(map(clean, re.findall(r"<p>(.*?)</p>", b))))
              for n, t, b in re.findall(r"<h2><span>(\d+)</span> (.*?)</h2>(.*?)</section>", page, re.S)]
    written = re.findall(r"^## (\d+)\. (.+?)\n\n([\s\S]+?)(?=\n\n## |\Z)", markdown.strip(), re.M)
    if wanted != actual or wanted != written:
        raise SystemExit(f"{kind} sections differ")
    if kind == "terms":
        terms = kt.split("private val termsOfServiceSections")[1]
        bundled = [(n, json.loads(t), json.loads(b)) for n, t, b in re.findall(
            r'number = "(\d+)",\s+mascotId = ".+?",\s+title = (".+?"),\s+body = (".+")', terms)]
        if bundled != wanted:
            raise SystemExit("Offline terms differ")
print("Editor, offline, Markdown and HTML policy copies agree")

guide = Path("docs/parents.html").read_text()
for heading, body in re.findall(r'<h2><span>\d+</span> (.*?)</h2>\s*<p>(.*?)</p>', guide):
    if json.dumps(clean(heading), ensure_ascii=False) not in kt or json.dumps(clean(body), ensure_ascii=False) not in kt:
        raise SystemExit("Offline parent guide mismatch")
if guide.count("<section>") != 5 or "legal_parents" not in kt:
    raise SystemExit("Parent guide unavailable")
