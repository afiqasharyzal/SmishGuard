"""Tkinter user interface (white + blue theme)."""
from __future__ import annotations

import queue
import threading
import tkinter as tk
from dataclasses import asdict
from datetime import datetime
from tkinter import messagebox

from . import config
from .detector import SmishDetector
from .models import Message, MessageStore, ScanResult
from .sources import SimulatedSource

C = config.COLORS
F = config.FONT


def font(size=10, weight="normal"):
    return (F, size, weight)


def fmt_time(iso: str) -> str:
    dt = datetime.fromisoformat(iso)
    return dt.strftime("%H:%M") if dt.date() == datetime.now().date() else dt.strftime("%d %b %H:%M")


def bind_click(widget, fn):
    """Bind a left click on a widget and all its children."""
    widget.bind("<Button-1>", lambda _e: fn())
    for child in widget.winfo_children():
        bind_click(child, fn)


class ScrollFrame(tk.Frame):
    def __init__(self, parent, bg):
        super().__init__(parent, bg=bg)
        self.canvas = tk.Canvas(self, bg=bg, highlightthickness=0)
        self.bar = tk.Scrollbar(self, orient="vertical", command=self.canvas.yview)
        self.inner = tk.Frame(self.canvas, bg=bg)
        self._win = self.canvas.create_window((0, 0), window=self.inner, anchor="nw")
        self.canvas.configure(yscrollcommand=self.bar.set)
        self.bar.pack(side="right", fill="y")
        self.canvas.pack(side="left", fill="both", expand=True)
        self.inner.bind("<Configure>", lambda _e: self.canvas.configure(scrollregion=self.canvas.bbox("all")))
        self.canvas.bind("<Configure>", lambda e: self.canvas.itemconfigure(self._win, width=e.width))

    def clear(self):
        for child in self.inner.winfo_children():
            child.destroy()

    def to_bottom(self):
        self.update_idletasks()
        self.canvas.yview_moveto(1.0)


class SmishGuardApp(tk.Tk):
    def __init__(self):
        super().__init__()
        self.title(config.APP_NAME)
        self.geometry("1020x660")
        self.minsize(820, 520)
        self.configure(bg=C["white"])

        self.store = MessageStore(config.DATA_FILE)
        self.detector = SmishDetector()
        self.source = SimulatedSource()
        self.selected: str | None = None

        self.jobs: queue.Queue = queue.Queue()
        self.results: queue.Queue = queue.Queue()

        self._build_topbar()
        self._build_statusbar()
        self._build_body()

        self.source.start(self.receive)
        self.bind_all("<MouseWheel>", self._on_wheel)

        threading.Thread(target=self._worker, daemon=True).start()
        for msg in self.store.pending():  # re-scan anything left unscanned last session
            self.jobs.put((msg.id, msg.text))

        self.refresh_sidebar()
        self.render_thread()
        self.after(150, self._poll)
        self.protocol("WM_DELETE_WINDOW", self._close)

    # ------------------------------------------------------------ layout
    def _build_topbar(self):
        bar = tk.Frame(self, bg=C["primary"], height=56)
        bar.pack(fill="x")
        bar.pack_propagate(False)
        tk.Label(bar, text="SmishGuard", bg=C["primary"], fg="white", font=font(16, "bold")).pack(side="left", padx=18)
        tk.Label(bar, text="Messages checked for scams before you read them",
                 bg=C["primary"], fg="#CFE0FF", font=font(10)).pack(side="left")

        def top_button(text, command):
            b = tk.Button(bar, text=text, command=command, bg="white", fg=C["primary"], bd=0,
                          activebackground=C["primary_soft"], activeforeground=C["primary"],
                          font=font(10, "bold"), padx=14, pady=5, cursor="hand2")
            b.pack(side="right", padx=(0, 12), pady=12)
            return b

        top_button("Receive message", self.open_receive_dialog)
        mb = tk.Menubutton(bar, text="Samples  ▾", bg="white", fg=C["primary"], bd=0, relief="flat",
                           activebackground=C["primary_soft"], activeforeground=C["primary"],
                           font=font(10, "bold"), padx=14, pady=5, cursor="hand2")
        menu = tk.Menu(mb, tearoff=0, bg="white", fg=C["text"], activebackground=C["primary_soft"],
                       activeforeground=C["primary"], font=font(10))
        for sender, text in self.source.samples:
            menu.add_command(label=f"{sender}: {text[:42]}…" if len(text) > 42 else f"{sender}: {text}",
                             command=lambda s=sender, t=text: self.source.deliver(s, t))
        menu.add_separator()
        menu.add_command(label="Clear all messages", command=self.clear_all)
        mb.configure(menu=menu)
        mb.pack(side="right", padx=(0, 10), pady=12)

    def _build_statusbar(self):
        self.status = tk.Label(self, text=self.detector.describe(), anchor="w", bg=C["primary_soft"],
                               fg=C["primary"], font=font(9), padx=14, pady=5)
        self.status.pack(side="bottom", fill="x")

    def _build_body(self):
        body = tk.Frame(self, bg=C["white"])
        body.pack(fill="both", expand=True)

        # sidebar
        side = tk.Frame(body, bg=C["white"], width=310)
        side.pack(side="left", fill="y")
        side.pack_propagate(False)
        tk.Label(side, text="Conversations", bg=C["white"], fg=C["text"], font=font(12, "bold"),
                 anchor="w").pack(fill="x", padx=16, pady=(14, 8))
        self.sidebar = ScrollFrame(side, C["white"])
        self.sidebar.pack(fill="both", expand=True)
        tk.Frame(body, bg=C["line"], width=1).pack(side="left", fill="y")

        # chat pane
        chat = tk.Frame(body, bg=C["chat_bg"])
        chat.pack(side="left", fill="both", expand=True)

        self.chat_header = tk.Frame(chat, bg=C["white"], height=62)
        self.chat_header.pack(fill="x")
        self.chat_header.pack_propagate(False)
        self.header_title = tk.Label(self.chat_header, text="", bg=C["white"], fg=C["text"],
                                     font=font(13, "bold"), anchor="w")
        self.header_title.pack(fill="x", padx=18, pady=(10, 0))
        self.header_sub = tk.Label(self.chat_header, text="", bg=C["white"], fg=C["muted"],
                                   font=font(9), anchor="w")
        self.header_sub.pack(fill="x", padx=18)
        tk.Frame(chat, bg=C["line"], height=1).pack(fill="x")

        composer = tk.Frame(chat, bg=C["white"])
        composer.pack(side="bottom", fill="x")
        tk.Frame(composer, bg=C["line"], height=1).pack(fill="x")
        row = tk.Frame(composer, bg=C["white"])
        row.pack(fill="x", padx=14, pady=10)
        self.reply_var = tk.StringVar()
        self.reply_entry = tk.Entry(row, textvariable=self.reply_var, font=font(11), bd=0, bg=C["chat_bg"],
                                    fg=C["text"], insertbackground=C["primary"], relief="flat",
                                    highlightthickness=1, highlightbackground=C["line"],
                                    highlightcolor=C["primary"])
        self.reply_entry.pack(side="left", fill="x", expand=True, ipady=8, padx=(0, 10))
        self.reply_entry.bind("<Return>", lambda _e: self.send_reply())
        self.send_btn = tk.Button(row, text="Send", command=self.send_reply, bg=C["primary"], fg="white",
                                  activebackground=C["primary_dark"], activeforeground="white", bd=0,
                                  font=font(10, "bold"), padx=20, pady=7, cursor="hand2")
        self.send_btn.pack(side="right")

        self.thread = ScrollFrame(chat, C["chat_bg"])
        self.thread.pack(fill="both", expand=True)

    # ------------------------------------------------------------ sidebar
    def refresh_sidebar(self):
        self.sidebar.clear()
        senders = self.store.senders()
        if not senders:
            tk.Label(self.sidebar.inner, text="No messages yet.\nUse Samples or Receive message\nto try the scanner.",
                     bg=C["white"], fg=C["muted"], font=font(10), justify="left").pack(padx=16, pady=20, anchor="w")
            return
        for sender in senders:
            self._sidebar_row(sender)

    def _worst_level(self, sender: str) -> str:
        levels = [m.scan["level"] for m in self.store.thread(sender) if m.direction == "in" and m.scan]
        if "danger" in levels:
            return "danger"
        if "suspicious" in levels:
            return "suspicious"
        return "safe"

    def _sidebar_row(self, sender: str):
        thread = self.store.thread(sender)
        last = thread[-1]
        bg = C["primary_soft"] if sender == self.selected else C["white"]
        row = tk.Frame(self.sidebar.inner, bg=bg, cursor="hand2")
        row.pack(fill="x")

        avatar = tk.Label(row, text=sender[:1].upper(), bg=C["primary"], fg="white", font=font(12, "bold"),
                          width=3, height=1)
        avatar.pack(side="left", padx=(14, 10), pady=12)

        text = tk.Frame(row, bg=bg)
        text.pack(side="left", fill="x", expand=True, pady=8)
        top = tk.Frame(text, bg=bg)
        top.pack(fill="x")
        tk.Label(top, text=sender, bg=bg, fg=C["text"], font=font(10, "bold"), anchor="w").pack(side="left")
        tk.Label(top, text=fmt_time(last.timestamp), bg=bg, fg=C["muted"], font=font(8)).pack(side="right", padx=12)
        preview = last.text.replace("\n", " ")
        tk.Label(text, text=(preview[:34] + "…") if len(preview) > 34 else preview, bg=bg, fg=C["muted"],
                 font=font(9), anchor="w").pack(fill="x")

        level = self._worst_level(sender)
        if level != "safe":
            fg = C["danger_fg"] if level == "danger" else C["warn_fg"]
            tk.Label(row, text="⚠", bg=bg, fg=fg, font=font(12, "bold")).pack(side="right", padx=12)

        tk.Frame(self.sidebar.inner, bg=C["line"], height=1).pack(fill="x", padx=14)
        bind_click(row, lambda s=sender: self.select(s))

    def select(self, sender: str):
        self.selected = sender
        self.refresh_sidebar()
        self.render_thread()
        self.reply_entry.focus_set()

    # ------------------------------------------------------------ chat pane
    def render_thread(self):
        self.thread.clear()
        if not self.selected or self.selected not in self.store.senders():
            self.selected = None
            self.header_title.config(text="Select a conversation")
            self.header_sub.config(text="")
            tk.Label(self.thread.inner, text="Pick a conversation on the left,\nor load a sample message to begin.",
                     bg=C["chat_bg"], fg=C["muted"], font=font(11), justify="center").pack(pady=120)
            return

        messages = self.store.thread(self.selected)
        flagged = sum(1 for m in messages if m.scan and m.scan["level"] in ("danger", "suspicious"))
        self.header_title.config(text=self.selected)
        self.header_sub.config(text=f"{len(messages)} messages" + (f", {flagged} flagged" if flagged else ""))
        for msg in messages:
            self._bubble(msg)
        tk.Frame(self.thread.inner, bg=C["chat_bg"], height=12).pack()
        self.thread.to_bottom()

    def _bubble(self, msg: Message):
        out = msg.direction == "out"
        row = tk.Frame(self.thread.inner, bg=C["chat_bg"])
        row.pack(fill="x", padx=18, pady=(8, 0))
        col = tk.Frame(row, bg=C["chat_bg"])
        col.pack(side="right" if out else "left")

        bubble_bg = C["out_bubble"] if out else C["in_bubble"]
        bubble = tk.Frame(col, bg=bubble_bg, highlightthickness=0 if out else 1,
                          highlightbackground=C["in_border"])
        bubble.pack(anchor="e" if out else "w")
        tk.Label(bubble, text=msg.text, bg=bubble_bg, fg="white" if out else C["text"], font=font(11),
                 wraplength=420, justify="left").pack(padx=14, pady=(9, 2), anchor="w")
        tk.Label(bubble, text=fmt_time(msg.timestamp), bg=bubble_bg, fg="#BBD3FA" if out else C["muted"],
                 font=font(8)).pack(padx=14, pady=(0, 6), anchor="e")
        if not out:
            self._scan_chip(col, msg)

    def _scan_chip(self, parent, msg: Message):
        scan = msg.scan
        if scan is None:
            text, bg, fg = "Scanning…", C["primary_soft"], C["primary"]
        else:
            risk = f"{scan['risk']:.0%} risk"
            text, bg, fg = {
                "danger": (f"⚠ Likely smishing, {risk}", C["danger_bg"], C["danger_fg"]),
                "suspicious": (f"⚠ Suspicious, {risk}", C["warn_bg"], C["warn_fg"]),
                "safe": (f"✓ Looks safe, {risk}", C["safe_bg"], C["safe_fg"]),
            }.get(scan["level"], ("Scan failed", C["warn_bg"], C["warn_fg"]))

        chip = tk.Frame(parent, bg=bg)
        chip.pack(anchor="w", pady=(4, 0))
        tk.Label(chip, text=text, bg=bg, fg=fg, font=font(9, "bold")).pack(side="left", padx=(10, 6), pady=4)
        if scan and scan["level"] != "error":
            link = tk.Label(chip, text="Details", bg=bg, fg=fg, font=(F, 9, "underline"), cursor="hand2")
            link.pack(side="left", padx=(0, 10))
            link.bind("<Button-1>", lambda _e, s=scan: self.show_details(s))

    # ------------------------------------------------------------ actions
    def receive(self, sender: str, text: str):
        """Entry point for every incoming message (from any MessageSource)."""
        sender, text = sender.strip(), text.strip()
        if not sender or not text:
            return
        msg = self.store.add(Message(sender=sender, text=text, direction="in"))
        self.jobs.put((msg.id, msg.text))
        self.selected = sender
        self.refresh_sidebar()
        self.render_thread()

    def send_reply(self):
        text = self.reply_var.get().strip()
        if not text or not self.selected:
            return
        self.store.add(Message(sender=self.selected, text=text, direction="out"))
        self.reply_var.set("")
        self.refresh_sidebar()
        self.render_thread()

    def clear_all(self):
        if messagebox.askyesno(config.APP_NAME, "Delete all messages?"):
            self.store.clear()
            self.selected = None
            self.refresh_sidebar()
            self.render_thread()

    def open_receive_dialog(self):
        win = tk.Toplevel(self)
        win.title("Receive message")
        win.configure(bg=C["white"])
        win.transient(self)
        win.resizable(False, False)

        tk.Label(win, text="Simulate an incoming SMS", bg=C["white"], fg=C["text"],
                 font=font(12, "bold")).grid(row=0, column=0, sticky="w", padx=20, pady=(18, 10))
        tk.Label(win, text="From", bg=C["white"], fg=C["muted"], font=font(9)).grid(row=1, column=0, sticky="w", padx=20)
        sender = tk.Entry(win, font=font(11), width=44, relief="flat", highlightthickness=1,
                          highlightbackground=C["line"], highlightcolor=C["primary"])
        sender.grid(row=2, column=0, padx=20, pady=(2, 10), ipady=5)
        tk.Label(win, text="Message", bg=C["white"], fg=C["muted"], font=font(9)).grid(row=3, column=0, sticky="w", padx=20)
        body = tk.Text(win, font=font(11), width=44, height=6, relief="flat", wrap="word", highlightthickness=1,
                       highlightbackground=C["line"], highlightcolor=C["primary"])
        body.grid(row=4, column=0, padx=20, pady=(2, 14))

        def submit():
            self.source.deliver(sender.get(), body.get("1.0", "end"))
            win.destroy()

        tk.Button(win, text="Receive", command=submit, bg=C["primary"], fg="white", bd=0,
                  activebackground=C["primary_dark"], activeforeground="white", font=font(10, "bold"),
                  padx=22, pady=7, cursor="hand2").grid(row=5, column=0, sticky="e", padx=20, pady=(0, 18))
        sender.focus_set()

    def show_details(self, scan: dict):
        win = tk.Toplevel(self)
        win.title("Scan details")
        win.configure(bg=C["white"])
        win.transient(self)
        win.resizable(False, False)

        names = {"danger": "Likely smishing", "suspicious": "Suspicious", "safe": "Looks safe"}
        tk.Label(win, text=names.get(scan["level"], "Scan result"), bg=C["white"], fg=C["text"],
                 font=font(14, "bold")).pack(anchor="w", padx=22, pady=(18, 0))
        tk.Label(win, text=f"{scan['risk']:.0%} average risk. {scan['votes']} of {scan['total']} models flagged it.",
                 bg=C["white"], fg=C["muted"], font=font(10)).pack(anchor="w", padx=22, pady=(2, 12))

        table = tk.Frame(win, bg=C["white"])
        table.pack(fill="x", padx=22)
        for name, (label, conf) in scan["per_model"].items():
            r = tk.Frame(table, bg=C["chat_bg"])
            r.pack(fill="x", pady=2)
            tk.Label(r, text=name, bg=C["chat_bg"], fg=C["text"], font=font(10, "bold"), width=22,
                     anchor="w").pack(side="left", padx=10, pady=6)
            tk.Label(r, text=f"{label}  ({conf:.1f}%)", bg=C["chat_bg"], fg=C["primary"],
                     font=font(10)).pack(side="left")
        if scan.get("demo"):
            tk.Label(win, text="Demo mode: simple keyword rules, not the trained models.", bg=C["white"],
                     fg=C["warn_fg"], font=font(9)).pack(anchor="w", padx=22, pady=(10, 0))
        tk.Button(win, text="Close", command=win.destroy, bg=C["primary"], fg="white", bd=0,
                  activebackground=C["primary_dark"], activeforeground="white", font=font(10, "bold"),
                  padx=20, pady=6, cursor="hand2").pack(anchor="e", padx=22, pady=16)

    # ------------------------------------------------------------ background scanning
    def _worker(self):
        self.detector.load()
        self.results.put(("ready", None, None))
        while True:
            item = self.jobs.get()
            if item is None:
                return
            msg_id, text = item
            try:
                result = self.detector.scan(text)
            except Exception:  # noqa: BLE001
                result = ScanResult(0.0, "error", 0, 0, {})
            self.results.put(("scan", msg_id, result))

    def _poll(self):
        changed = False
        try:
            while True:
                kind, msg_id, result = self.results.get_nowait()
                if kind == "ready":
                    self.status.config(text=self.detector.describe())
                else:
                    self.store.set_scan(msg_id, asdict(result))
                    changed = True
        except queue.Empty:
            pass
        if changed:
            self.refresh_sidebar()
            self.render_thread()
        self.after(150, self._poll)

    # ------------------------------------------------------------ misc
    def _on_wheel(self, event):
        try:
            widget = self.winfo_containing(event.x_root, event.y_root)
        except KeyError:
            return
        while widget is not None:
            if isinstance(widget, ScrollFrame):
                step = -1 if event.delta > 0 else 1
                widget.canvas.yview_scroll(step, "units")
                return
            widget = widget.master

    def _close(self):
        self.jobs.put(None)
        self.destroy()


def run():
    SmishGuardApp().mainloop()
