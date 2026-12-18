"""Compare every numbered section, including paragraph order and dates."""
from pathlib import Path
import html
import json
import re

md = Path("PRIVACY_POLICY.md").read_text()
kt = Path("app/src/main/java/com/example/ui/components/LegalDocuments.kt").read_text()
web = Path("docs/privacy-policy.html").read_text()
deletion = Path("docs/delete-account.html").read_text()
date = re.search(r"Last updated [^*\n]+", md)[0]
if date not in web or f'if (isPrivacy) "{date}"' not in kt:
    raise SystemExit("Privacy dates differ")
expected = re.findall(r"^## (\d+)\. (.+?)\n\n([\s\S]+?)(?=\n\n## |\Z)", md.strip(), re.M)
android = [(num, json.loads(title), json.loads(body)) for num, title, body in
           re.findall(r'number = "(\d+)",\s+mascotId = ".+?",\s+title = (".+?"),\s+body = (".+")',
                      kt.split("private val privacyPolicySections")[1].split("private val termsOfServiceSections")[0])]
def clean(value):
    return html.unescape(re.sub("<[^>]+>", "", value))
pages = [(num, clean(title), "\n\n".join(map(clean, re.findall(r"<p>(.*?)</p>", body))))
         for num, title, body in re.findall(r"<h2><span>(\d+)</span> (.*?)</h2>(.*?)</section>", web, re.S)]
if len(expected) != 10 or android != expected or pages != expected:
    raise SystemExit(f"Privacy text mismatch. Sections md={len(expected)} Android={len(android)} web={len(pages)}")
for phrase in ("Rivals", "90 days", "180 days", "seven days", "support@potatomath.net",
               "without a fixed expiry", "Delete cloud account"):
    if phrase not in md or phrase not in clean(deletion):
        raise SystemExit("Check deletion disclosure for " + phrase)
print("Privacy and retention disclosures agree")
