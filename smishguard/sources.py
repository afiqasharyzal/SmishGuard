"""Where messages come from.

The UI only talks to a MessageSource, so swapping the simulator for a real
SMS feed later means writing one new subclass and nothing else.

Ideas for real sources:
  * TwilioSource   - Flask webhook receiving Twilio inbound SMS
  * AndroidSource  - read SMS from a phone via ADB / KDE Connect / Termux API
  * ExportSource   - watch a folder for SMS Backup & Restore XML exports
"""
from __future__ import annotations

from typing import Callable

OnMessage = Callable[[str, str], None]  # (sender, text)


class MessageSource:
    def start(self, on_message: OnMessage) -> None:
        self.on_message = on_message

    def stop(self) -> None:
        pass


SAMPLES = [
    ("Aiman", "Hey, are we still on for lunch tomorrow at 1pm?"),
    ("MAYBANK-ALERT", "Your account has been suspended. Verify your identity now at http://maybank-secure-login.xyz to avoid permanent closure."),
    ("PosLaju", "Your parcel is on hold due to an unpaid delivery fee of RM2.50. Pay now: http://bit.ly/pos-fee-my"),
    ("Mum", "Dinner's ready, come home soon!"),
    ("PRIZE-CENTER", "Congratulations! You won RM5,000. Claim your reward within 24 hours: http://claim-prize-now.top"),
]


class SimulatedSource(MessageSource):
    """Lets you type or load messages by hand to test the pipeline."""

    samples = SAMPLES

    def deliver(self, sender: str, text: str) -> None:
        self.on_message(sender, text)
