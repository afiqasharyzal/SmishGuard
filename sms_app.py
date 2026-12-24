r"""SmishGuard - entry point.

Run from the folder that also contains predict_email.py and model_artifacts/:
    .\venv\Scripts\python.exe sms_app.py
"""
from smishguard.ui import run

if __name__ == "__main__":
    run()
