import importlib.util
import unittest
from pathlib import Path

SPEC = importlib.util.spec_from_file_location(
    "reset_cosmos_demo", Path(__file__).with_name("reset-cosmos-demo.py")
)
reset = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(reset)


POM = (Path(__file__).resolve().parents[1] / "app/pom.xml").read_text()
CLEAN_POM = reset.remove_commons_text(POM) if reset.commons_text_version(POM) else POM


class PomTransforms(unittest.TestCase):
    def test_cleanup_restores_a_clean_baseline(self):
        self.assertIsNone(reset.commons_text_version(CLEAN_POM))

    def test_add_and_remove_round_trip(self):
        vulnerable = reset.add_commons_text(CLEAN_POM)
        self.assertEqual("1.9", reset.commons_text_version(vulnerable))
        self.assertIn("CVE-2022-42889", vulnerable)
        self.assertEqual(CLEAN_POM, reset.remove_commons_text(vulnerable))

    def test_remove_also_works_without_the_fixture_comment(self):
        vulnerable = reset.add_commons_text(CLEAN_POM)
        without_comment = vulnerable.replace(
            """        <!-- Intentional remediation fixture: CVE-2022-42889, fixed in 1.10.0.
             The app doesn't invoke Commons Text; see TALK_TRACK.md. -->
""",
            "",
        )
        self.assertEqual(CLEAN_POM, reset.remove_commons_text(without_comment))

    def test_add_refuses_a_duplicate(self):
        vulnerable = reset.add_commons_text(CLEAN_POM)
        with self.assertRaises(reset.ResetError):
            reset.add_commons_text(vulnerable)

    def test_remove_requires_the_dependency(self):
        with self.assertRaises(reset.ResetError):
            reset.remove_commons_text(CLEAN_POM)


class ResetState(unittest.TestCase):
    def pr(self, number, head="feature", base="main"):
        return {
            "number": number,
            "headRefName": head,
            "baseRefName": base,
            "url": f"https://example.test/{number}",
        }

    def test_fixed_main_needs_cleanup(self):
        action, pr = reset.next_action("1.10.0", [])
        self.assertEqual("create-cleanup", action)
        self.assertIsNone(pr)

    def test_clean_main_needs_a_fixture(self):
        action, _ = reset.next_action(None, [])
        self.assertEqual("create-fixture", action)

    def test_existing_cleanup_is_not_recreated(self):
        action, pr = reset.next_action("1.10.0", [self.pr(8, reset.RESET_BRANCH)])
        self.assertEqual("cleanup", action)
        self.assertEqual(8, pr["number"])

    def test_existing_fixture_is_not_recreated(self):
        action, pr = reset.next_action(None, [self.pr(9, reset.FIXTURE_BRANCH)])
        self.assertEqual("fixture", action)
        self.assertEqual(9, pr["number"])

    def test_open_remediation_takes_priority(self):
        prs = [
            self.pr(10, reset.FIXTURE_BRANCH),
            self.pr(11, "cosmos/fix", reset.FIXTURE_BRANCH),
        ]
        action, pr = reset.next_action(None, prs)
        self.assertEqual("remediation", action)
        self.assertEqual(11, pr["number"])


class HeroEmojiTest(unittest.TestCase):
    def test_reset_restores_the_rocket(self):
        self.assertEqual("demo.heroEmoji=🚀\n", reset.reset_hero_emoji("demo.heroEmoji=🛡️\n"))

    def test_reset_keeps_other_properties(self):
        self.assertEqual(
            "a=1\ndemo.heroEmoji=🚀\nb=2\n",
            reset.reset_hero_emoji("a=1\ndemo.heroEmoji=🛡️\nb=2\n"),
        )

    def test_reset_adds_a_missing_property(self):
        self.assertEqual("a=1\ndemo.heroEmoji=🚀\n", reset.reset_hero_emoji("a=1\n"))


class PruneTest(unittest.TestCase):
    def test_deletes_only_remediation_branches_without_an_open_pr(self):
        calls = []

        def fake_run(*args, **kwargs):
            calls.append(args)
            if args[:2] == ("git", "ls-remote"):
                return (
                    "a1\trefs/heads/cosmos/remediate-old\n"
                    "b2\trefs/heads/cosmos/remediate-in-review\n"
                )
            return ""

        original = reset.run
        reset.run = fake_run
        try:
            deleted = reset.prune_remediation_branches(
                [{"headRefName": "cosmos/remediate-in-review"}]
            )
        finally:
            reset.run = original
        self.assertEqual(["cosmos/remediate-old"], deleted)
        self.assertIn(("git", "push", "origin", "--delete", "cosmos/remediate-old"), calls)
        self.assertNotIn(
            ("git", "push", "origin", "--delete", "cosmos/remediate-in-review"), calls
        )


if __name__ == "__main__":
    unittest.main()
