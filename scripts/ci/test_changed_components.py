import unittest
from changed_components import classify


class PathSelectionTests(unittest.TestCase):
    def test_website_only(self):
        self.assertEqual(classify(["website/src/routes/+page.svelte"]), {"website"})

    def test_android_only(self):
        self.assertEqual(classify(["app/src/main/AndroidManifest.xml"]), {"android"})

    def test_shared(self):
        self.assertEqual(classify(["core/nepali-linguistics/build.gradle.kts"]), {"android", "ios", "website"})

    def test_mixed(self):
        self.assertEqual(classify(["website/package-lock.json", "app/build.gradle.kts"]), {"android", "website"})

    def test_docs_only(self):
        self.assertEqual(classify(["docs/PRODUCTION_DEPLOYMENT.md", "README.md"]), set())

    def test_unknown(self):
        self.assertEqual(classify(["new-shared-module/file"]), {"android", "ios", "website"})


if __name__ == "__main__":
    unittest.main()
