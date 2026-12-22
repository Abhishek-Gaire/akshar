# Nepali Grammar Skill (नेपाली व्याकरण / Nepali-Grammar-Skill)

[`SKILL.md`](SKILL.md) is the **`nepali-byakaran`** skill: a guide, written in Nepali, to Nepali grammar and spelling (वर्णविन्यास, शुद्धलेखन, पदयोग, कारक, क्रिया, वाक्य शुद्धि). It covers proofreading and editing Nepali text and choosing Romanized Nepali candidates. It also sets out how a keyboard or writing assistant should decide between keeping, suggesting and fixing a word in context.

**Status: reference only, not in use yet.**

- The keyboard, the Akshar Engine, the dictionary pipeline and CI do not read this file.
- It is not an active Claude Code skill. It is kept outside `.claude/skills/`, so agents working in this repository do not load it automatically.
- It is kept for future work on the Akshar Corpus and the Nepali dictionary, for example:
  - spelling and grammar rules for checking vocabulary;
  - candidate ranking for Romanized and glide input;
  - test cases for context-aware suggestions.
- To try it with Claude Code later, copy this folder to `.claude/skills/nepali-byakaran/`.

**Provenance:** provided by the project owner on 2026-12-22 and stored unchanged (SHA-256 `8672d18e96e67ca099808d01f45936b174b8eef70b63b4ead325d961fe9db44d`). It is project documentation under the repository's license. Any rule taken from it into code or data still needs review by Nepali speakers before release, as [AI_POLICY.md](../../../AI_POLICY.md) requires for linguistic changes.
