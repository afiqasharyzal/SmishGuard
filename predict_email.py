from pathlib import Path

import joblib
import numpy as np
from tensorflow.keras.models import load_model
from tensorflow.keras.preprocessing.sequence import pad_sequences


ARTIFACT_DIR = Path(__file__).resolve().parent / "model_artifacts"


def load_artifacts():
    """Load the exported text processors and trained models."""
    required_files = [
        "tfidf_vectorizer.joblib",
        "label_encoder.joblib",
        "text_tokenizer.joblib",
        "sequence_max_length.joblib",
        "traditional_models.joblib",
        "simple_rnn.keras",
        "lstm.keras",
        "bidirectional_lstm.keras",
        "gru.keras",
    ]
    missing_files = [name for name in required_files if not (ARTIFACT_DIR / name).is_file()]
    if missing_files:
        missing = ", ".join(missing_files)
        raise FileNotFoundError(
            f"Missing model files in {ARTIFACT_DIR}: {missing}\n"
            "Run the notebook's 'Export trained models for later use' cell first."
        )

    vectorizer = joblib.load(ARTIFACT_DIR / "tfidf_vectorizer.joblib")
    label_encoder = joblib.load(ARTIFACT_DIR / "label_encoder.joblib")
    tokenizer = joblib.load(ARTIFACT_DIR / "text_tokenizer.joblib")
    max_len = joblib.load(ARTIFACT_DIR / "sequence_max_length.joblib")
    traditional_models = joblib.load(ARTIFACT_DIR / "traditional_models.joblib")

    traditional_models.pop("Decision Tree", None)

    neural_models = {
        "Simple RNN": load_model(ARTIFACT_DIR / "simple_rnn.keras"),
        "LSTM": load_model(ARTIFACT_DIR / "lstm.keras"),
        "Bidirectional LSTM": load_model(ARTIFACT_DIR / "bidirectional_lstm.keras"),
        "GRU": load_model(ARTIFACT_DIR / "gru.keras"),
    }

    return vectorizer, label_encoder, tokenizer, max_len, traditional_models, neural_models


def classify_email(text, artifacts):
    """Return each model's classification and estimated confidence."""
    vectorizer, label_encoder, tokenizer, max_len, traditional_models, neural_models = artifacts
    tfidf_features = vectorizer.transform([text])
    sequence = pad_sequences(
        tokenizer.texts_to_sequences([text]),
        maxlen=max_len,
        padding="post",
    )

    results = {}

    for model_name, classifier in traditional_models.items():
        probabilities = classifier.predict_proba(tfidf_features)[0]
        class_index = int(np.argmax(probabilities))
        class_id = int(classifier.classes_[class_index])
        label = label_encoder.inverse_transform([class_id])[0]
        confidence = float(probabilities[class_index]) * 100
        results[model_name] = (label, confidence)

    for model_name, model in neural_models.items():
        class_one_probability = float(np.asarray(model.predict(sequence, verbose=0)).reshape(-1)[0])
        class_id = int(class_one_probability >= 0.5)
        label = label_encoder.inverse_transform([class_id])[0]
        confidence = class_one_probability if class_id == 1 else 1 - class_one_probability
        results[model_name] = (label, confidence * 100)

    return results


def main():
    artifacts = load_artifacts()
    print("Paste an email message below. Type END on its own line when finished.")
    print("Type QUIT on the first line to exit.\n")

    while True:
        lines = []
        while True:
            line = input()
            if not lines and line.strip().lower() in {"quit", "exit"}:
                print("Exiting.")
                return
            if line.strip().upper() == "END":
                break
            lines.append(line)

        text = "\n".join(lines).strip()
        if not text:
            print("No email text entered. Paste a message, or type QUIT to exit.\n")
            continue

        print("\nPredictions:")
        for model_name, (label, confidence) in classify_email(text, artifacts).items():
            print(f"{model_name}: {label} ({confidence:.2f}% estimated confidence)")
        print("Confidence values are estimates, not guarantees.\n")
        print("Paste another message, or type QUIT on the first line to exit.")


if __name__ == "__main__":
    main()
