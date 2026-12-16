#!/usr/bin/env python3
"""Tests for the runners' memory limit (agents.py start --mem-limit): size parsing, finding a limit the
runner already inherits, and, where a systemd user manager runs, that a wrapped runner really lands in the
limited slice with its own pid and session (start/stop/status track that pid).
The systemd test uses a throwaway slice, never tfp-agents.slice. Run: python3 tests/test_mem_limit.py"""
import argparse, os, shutil, subprocess, sys, tempfile, unittest
from pathlib import Path
from unittest import mock

SRC = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SRC))
sys.dont_write_bytecode = True
import agents as A  # noqa: E402

G = 1024 ** 3


class MemSize(unittest.TestCase):
    def test_sizes(self):
        self.assertEqual(A.mem_size("20G"), 20 * G)
        self.assertEqual(A.mem_size("20GiB"), 20 * G)
        self.assertEqual(A.mem_size("1.5g"), int(1.5 * G))
        self.assertEqual(A.mem_size("2048M"), 2 * G)
        self.assertEqual(A.mem_size(str(4 * G)), 4 * G)
        self.assertEqual(A.mem_size(" Auto "), "auto")
        self.assertEqual(A.mem_size("off"), "off")

    def test_rejects_nonsense_and_tiny(self):
        for v in ("lots", "20X", "-1G", "", "512M"):
            with self.assertRaises(argparse.ArgumentTypeError, msg=v):
                A.mem_size(v)


class Inherited(unittest.TestCase):
    def tree(self, limits):
        """Fake cgroup v2 tree: {relative path: memory.max content}; returns (proc_cgroup file, root)."""
        root = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, root)
        leaf = "user.slice/user@1000.service/app.slice/term.scope"
        (root / leaf).mkdir(parents=True)
        for rel, v in limits.items():
            (root / rel / "memory.max").write_text(v + "\n")
        pc = root / "cgroup"
        pc.write_text(f"0::/{leaf}\n")
        return str(pc), str(root)

    def test_none_when_unlimited(self):
        pc, root = self.tree({"user.slice": "max", "user.slice/user@1000.service/app.slice/term.scope": "max"})
        self.assertIsNone(A.inherited_mem_limit(pc, root))

    def test_finds_nearest_limited_ancestor(self):
        pc, root = self.tree({"user.slice": str(30 * G), "user.slice/user@1000.service/app.slice": str(19 * G)})
        self.assertEqual(A.inherited_mem_limit(pc, root), ("/user.slice/user@1000.service/app.slice", 19 * G))

    def test_cgroup_v1_or_missing(self):
        root = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, root)
        (root / "cgroup").write_text("12:memory:/foo\n")
        self.assertIsNone(A.inherited_mem_limit(str(root / "cgroup"), str(root)))
        self.assertIsNone(A.inherited_mem_limit(str(root / "nope"), str(root)))


class Wrap(unittest.TestCase):
    def test_off_and_non_linux_add_nothing(self):
        self.assertEqual(A.mem_wrap("off"), [])
        with mock.patch.object(A.sys, "platform", "darwin"):
            self.assertEqual(A.mem_wrap(4 * G), [])

    def test_inherited_limit_is_kept(self):
        with mock.patch.object(A.sys, "platform", "linux"), \
                mock.patch.object(A, "inherited_mem_limit", return_value=("/x.slice", 8 * G)), \
                mock.patch.object(A, "sh") as sh:
            self.assertEqual(A.mem_wrap("auto"), [])
            sh.assert_not_called()

    def test_auto_is_share_of_ram(self):
        calls = []

        def fake_sh(*a, **k):
            calls.append(a)
            return subprocess.CompletedProcess(a, 0, stdout=str(6 * G), stderr="")
        with mock.patch.object(A.sys, "platform", "linux"), \
                mock.patch.object(A, "inherited_mem_limit", return_value=None), \
                mock.patch.object(A, "mem_total", return_value=10 * G), \
                mock.patch.object(A.shutil, "which", side_effect=lambda n: "/usr/bin/" + n), \
                mock.patch.object(A, "sh", side_effect=fake_sh):
            wrap = A.mem_wrap("auto")
        self.assertEqual(wrap[:4], ["/usr/bin/systemd-run", "--user", "--scope", f"--slice={A.MEM_SLICE}"])
        setp = calls[0]
        self.assertIn("--runtime", setp)
        self.assertIn(f"MemoryMax={6 * G}", setp)
        self.assertIn(f"MemoryHigh={6 * G * 85 // 100}", setp)
        self.assertIn(f"MemorySwapMax={min(2 * G, 6 * G // 4)}", setp)

    def test_systemd_failure_runs_unlimited(self):
        with mock.patch.object(A.sys, "platform", "linux"), \
                mock.patch.object(A, "inherited_mem_limit", return_value=None), \
                mock.patch.object(A.shutil, "which", side_effect=lambda n: "/usr/bin/" + n), \
                mock.patch.object(A, "sh", return_value=subprocess.CompletedProcess([], 1, "", "no bus")):
            self.assertEqual(A.mem_wrap(4 * G), [])


def systemd_user():
    if not sys.platform.startswith("linux") or not shutil.which("systemd-run"):
        return False
    return subprocess.run(["systemctl", "--user", "is-system-running"], capture_output=True).returncode in (0, 1) \
        and bool(subprocess.run(["systemctl", "--user", "show", "-p", "Version"], capture_output=True).stdout)


@unittest.skipUnless(systemd_user(), "needs a systemd user manager")
class RealSlice(unittest.TestCase):
    def test_runner_lands_in_limited_slice_with_same_pid(self):
        slice_ = f"tfptest{os.getpid()}.slice"
        self.addCleanup(subprocess.run, ["systemctl", "--user", "revert", slice_], capture_output=True)
        self.addCleanup(subprocess.run, ["systemctl", "--user", "stop", slice_], capture_output=True)
        with mock.patch.object(A, "MEM_SLICE", slice_), mock.patch.object(A, "inherited_mem_limit", return_value=None):
            wrap = A.mem_wrap(2 * G)
        self.assertTrue(wrap, "mem_wrap added no systemd-run prefix")
        code = ("import os; print(os.getpid(), os.getsid(0)); "
                "rel = open('/proc/self/cgroup').read().split('::')[1].strip(); print(rel); "
                "print(open('/sys/fs/cgroup' + rel + '/../memory.max').read().strip())")
        p = subprocess.Popen([*wrap, sys.executable, "-c", code], stdout=subprocess.PIPE, text=True,
                             start_new_session=True)
        out, _ = p.communicate(timeout=30)
        pid_sid, cg, mx = out.split("\n")[:3]
        self.assertEqual(pid_sid, f"{p.pid} {p.pid}", "runner must keep the pid and own session agents.py tracks")
        self.assertIn(f"/{slice_}/", cg)
        self.assertEqual(int(mx), 2 * G)


if __name__ == "__main__":
    unittest.main()
