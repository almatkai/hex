//! The model and language a paired phone dictates on: what Hex holds now,
//! the installed models it could switch to, and a switch the phone asks for.
//! A phone never downloads or imports a model; it picks among installed ones,
//! and the app prepares the switch like a choice made in its own picker.
use std::sync::Mutex;

use serde::Serialize;

use super::HttpResponse;
use crate::transcription::models::{
    self, AUTO_LANGUAGE, ModelDefinition, TranscriptionModelId, TranscriptionSelection,
};

struct Known {
    /// The app's saved selection, for a language its model also supports.
    current: Option<TranscriptionSelection>,
    /// Labs › Switch model with keyboard's choices: the person's own model
    /// for a language, used when the phone names a language without a model.
    mapped: Vec<TranscriptionSelection>,
    /// The switch a phone asked for, until the app takes it.
    requested: Option<TranscriptionSelection>,
}

static KNOWN: Mutex<Known> = Mutex::new(Known {
    current: None,
    mapped: Vec::new(),
    requested: None,
});

fn known() -> std::sync::MutexGuard<'static, Known> {
    KNOWN.lock().unwrap_or_else(|error| error.into_inner())
}

pub(super) fn configure(settings: &crate::app_settings::AppSettings) {
    let mut known = known();
    known.current = Some(settings.transcription.clone());
    known.mapped = settings
        .keyboard_model_switching
        .mappings
        .values()
        .map(|choice| TranscriptionSelection {
            model: choice.model,
            language: choice.language.clone(),
        })
        .collect();
}

/// The switch a paired phone asked for, once. Only the Windows app prepares
/// it; other hosts answer that their model is fixed.
#[cfg_attr(not(windows), allow(dead_code))]
pub(crate) fn take_requested() -> Option<TranscriptionSelection> {
    known().requested.take()
}

/// Whether the phone can switch this host's model.
fn switchable() -> bool {
    cfg!(windows)
}

fn held() -> Option<TranscriptionSelection> {
    crate::transcription::engine::TranscriptionEngine::shared()
        .and_then(|engine| engine.held_selection())
}

/// Installed, verified and able to transcribe `language`, with no download.
fn usable(model: &ModelDefinition, language: &str) -> bool {
    model.available()
        && model.supports_language(language)
        && models::is_installed(model, language)
        && models::is_verified(model)
}

#[derive(Serialize)]
struct ModelEntry {
    id: String,
    name: String,
    languages: Vec<&'static str>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct Status {
    model: Option<String>,
    language: Option<String>,
    /// The engine holds it now; otherwise it is the saved choice, not loaded.
    loaded: bool,
    switchable: bool,
    models: Vec<ModelEntry>,
}

fn status() -> Status {
    let held = held();
    let loaded = held.is_some();
    let selection = held.or_else(|| known().current.clone());
    let models = models::all_models()
        .into_iter()
        .filter(|model| model.available())
        .filter_map(|model| {
            let languages: Vec<_> = model
                .language_choices()
                .into_iter()
                .filter(|language| *language != AUTO_LANGUAGE)
                .collect();
            let installed = languages.first().is_some_and(|language| {
                models::is_installed(&model, language) && models::is_verified(&model)
            });
            installed.then(|| ModelEntry {
                id: model.id.as_str().to_string(),
                name: model.name.to_string(),
                languages,
            })
        })
        .collect();
    Status {
        model: selection
            .as_ref()
            .map(|selection| selection.model.as_str().to_string()),
        language: selection.map(|selection| selection.language),
        loaded,
        switchable: switchable(),
        models,
    }
}

/// The selection for `language`: `model` when the phone names one, else the
/// person's own mapping for the language, the current model when it supports
/// the language, or the first installed model in the picker's order.
fn resolve(
    model: Option<TranscriptionModelId>,
    language: &str,
) -> Result<TranscriptionSelection, &'static str> {
    let language = models::known_language(language)
        .filter(|language| *language != AUTO_LANGUAGE)
        .ok_or("unsupported-language")?;
    let pick = |id: TranscriptionModelId| {
        usable(&models::definition(id), language).then(|| TranscriptionSelection {
            model: id,
            language: language.into(),
        })
    };
    if let Some(id) = model {
        return pick(id).ok_or("model-unavailable");
    }
    let (mapped, current) = {
        let known = known();
        (known.mapped.clone(), known.current.clone())
    };
    mapped
        .iter()
        .filter(|selection| selection.language == language)
        .find_map(|selection| pick(selection.model))
        .or_else(|| current.and_then(|selection| pick(selection.model)))
        .or_else(|| {
            models::picker_models(language)
                .into_iter()
                .find_map(|(model, _)| pick(model.id))
        })
        .ok_or("no-model-for-language")
}

/// `GET /selection` reports; `POST /selection?language=ru[&model=id]` asks
/// the app to hold that selection and answers at once: `ready` once the
/// engine holds it, so the phone asks again until it does.
pub(super) fn respond(method: &str, path: &str) -> HttpResponse {
    if method == "GET" {
        return HttpResponse::json(200, &status());
    }
    let mut model = None;
    let mut language = None;
    let query = path.split_once('?').map(|(_, query)| query).unwrap_or("");
    for (name, value) in url::form_urlencoded::parse(query.as_bytes()) {
        match name.as_ref() {
            "model" => match value.parse::<TranscriptionModelId>() {
                Ok(id) => model = Some(id),
                Err(_) => return HttpResponse::code(400, "unknown-model"),
            },
            "language" => language = Some(value.into_owned()),
            _ => return HttpResponse::code(400, "invalid-request"),
        }
    }
    let Some(language) = language else {
        return HttpResponse::code(400, "invalid-request");
    };
    let selection = match resolve(model, &language) {
        Ok(selection) => selection,
        Err(code) => return HttpResponse::code(409, code),
    };
    let ready = held().as_ref() == Some(&selection);
    if !ready {
        if !switchable() {
            return HttpResponse::code(409, "selection-fixed");
        }
        known().requested = Some(selection.clone());
    }
    HttpResponse::json(
        200,
        &serde_json::json!({
            "model": selection.model.as_str(),
            "language": selection.language,
            "ready": ready,
        }),
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_phone_names_a_known_language_and_only_installed_models() {
        assert_eq!(resolve(None, "auto"), Err("unsupported-language"));
        assert_eq!(resolve(None, "zz"), Err("unsupported-language"));
        // A model that cannot transcribe the language is never switched to.
        assert_eq!(
            resolve(Some(TranscriptionModelId::GigaAmV3), "en"),
            Err("model-unavailable")
        );
        assert_eq!(respond("POST", "/selection").status, 400);
        assert_eq!(
            respond("POST", "/selection?model=nope&language=ru").status,
            400
        );
        assert_eq!(respond("POST", "/selection?language=ru&x=1").status, 400);
        let status = respond("GET", "/selection");
        assert_eq!(status.status, 200);
        let status: serde_json::Value = serde_json::from_slice(&status.body).unwrap();
        assert_eq!(status["switchable"], cfg!(windows));
        assert!(status["models"].is_array());
    }
}
