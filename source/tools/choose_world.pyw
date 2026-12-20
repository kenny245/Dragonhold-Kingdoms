"""Dragonhold 1.3.0 optional file picker. All world changes stay in a new sibling folder."""
from pathlib import Path
import sys


def destination(world):
    world = world.resolve(strict=True)
    if not (world / "level.dat").is_file():
        raise ValueError("请选择包含 level.dat 的世界文件夹。\nSelect a folder containing level.dat.")
    return world.with_name(world.name + "-Dragonhold-1.3")


def main():
    import tkinter as tk
    from tkinter import filedialog, messagebox
    window = tk.Tk()
    window.withdraw()
    title = "龙冠诸国 1.3.0 · Upgrade a world copy"
    try:
        from prepare_citizens import prepare
        chosen = sys.argv[1] if len(sys.argv) == 2 else filedialog.askdirectory(
            title="选择已关闭的世界副本 · Select a closed world copy", mustexist=True)
        if not chosen:
            return
        source = Path(chosen)
        target = destination(source)
        if (target / "level.dat").exists():
            raise FileExistsError("已存在完整副本，保留原样。\nA complete copy already exists.\n" + str(target))
        if not messagebox.askokcancel(title, "请先退出游戏并保留原存档。\nClose the game and keep your backup.\n\n"
                                     + str(source) + "\n↓\n" + str(target)):
            return
        count, states = prepare(source, target)
        later = states.get("defer", 0) + states.get("other-dimension", 0)
        messagebox.showinfo(title, f"已转换 {count} 人，暂缓 {later} 人。\nConverted {count} residents, deferred {later}."
                            + "\n\n请在同一 Minecraft 版本中进入新副本。\nUse this copy in the same Minecraft version.\n"
                            + str(target))
    except (Exception, SystemExit) as error:
        messagebox.showerror(title, "转换未完成，请保留原件。\nKeep the original world.\n\n" + str(error))
    finally:
        window.destroy()


if __name__ == "__main__":
    main()
