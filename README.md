# SmishGuard

SmishGuard scans incoming Android messages for phishing language. The Kotlin and Jetpack Compose app sends message text to a Python server. Users can submit individual links to VirusTotal, review model scores, label contacts and export CSV reports.

## Run the server

From the project root in Windows PowerShell with Python 3.11, run

```powershell
python -m venv venv
.\venv\Scripts\python.exe -m pip install -r requirements.txt
.\venv\Scripts\python.exe server.py
```

The server falls back to keyword rules when model files are missing. For optional URL checks, create a local `.env` beside `server.py` containing `VIRUSTOTAL_API_KEY=your_key_here` and restart the server.

## Run Android

Open `android/` in Android Studio with SDK 34 and Gradle 8.7. Run the app on Android 8.0 or later. Under **Account → Scan server**, enter the address printed by the server. The emulator uses `http://10.0.2.2:5000`. Use a trusted local network because HTTP sends SMS content in plain text. See [mobile setup](README_MOBILE.md).

## Train the models

Place the [phishing email dataset](https://www.kaggle.com/datasets/subhajournal/phishingemails) at `dataset/Phishing_Email.csv`. Install Jupyter, pandas, matplotlib, seaborn, plotly and wordcloud in the same environment. Run [the training notebook](phishing-email-detection-using-deep-learning.ipynb) from the project root, including its final export cell. Restart the server after it writes `model_artifacts/`.

The scanner uses six classifiers on TF-IDF features and four sequence models. It excludes the standalone decision tree during loading. The training data is email-based. SMS performance requires separate evaluation.

For the desktop simulator, run `python sms_app.py` in the activated environment.
