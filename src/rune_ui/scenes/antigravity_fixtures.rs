//! This fork's Antigravity scenes' states.

use super::*;

pub(super) fn antigravity_settings(ui: &mut Ui, caps: platform::Capabilities, signed_in: bool) {
    *ui = mac_fixture();
    ui.platform = platform::PlatformState::preview(caps);
    ui.settings.labs.antigravity_summaries = true;
    ui.settings.meetings.summaries = crate::app_settings::MeetingSummaries::Antigravity;
    ui.meetings.view = meetings::View::Settings;
    ui.pane = Pane::Meetings;
    ui.antigravity = antigravity::Account::fixture(signed_in);
}

pub(super) fn rewriting_scene(ui: &mut Ui, signed_in: bool, translate: bool) {
    use crate::app_settings::{RewriteLanguage, RewriteProvider, RewriteStyle};
    *ui = portal_fixture();
    modes::fixture(ui);
    ui.settings.labs.antigravity_rewriting = true;
    let rewrite = &mut ui.settings.dictation_processing.modes[0].post_processing;
    rewrite.provider = RewriteProvider::Antigravity;
    rewrite.style = if translate {
        RewriteStyle::Translate
    } else {
        RewriteStyle::Punctuate
    };
    rewrite.target_language = RewriteLanguage::Kazakh;
    ui.antigravity = antigravity::Account::fixture(signed_in);
    ui.models = models::Models::fixture_not_running();
    ui.pane = Pane::Modes;
}
