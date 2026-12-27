function [paths, growth_mat] = get_export_paths(country)
% GET_EXPORT_PATHS  Select the bundle for the handoff saved by ramsey_trend.
% Both exporters use the same resolved destination, including for standalone runs.
    growth_mat = artifact_path('output', sprintf('ramsey_trend_%s.mat', lower(country)));
    if ~isfile(growth_mat)
        error('get_export_paths:MissingTrend', 'Run ramsey_trend before exporting: %s', growth_mat);
    end
    state = load(growth_mat, 'simpaths_handoff_time');
    if ~isfield(state, 'simpaths_handoff_time') || isempty(state.simpaths_handoff_time)
        error('get_export_paths:MissingHandoff', 'No handoff recorded in %s. Re-run ramsey_trend.', growth_mat);
    end
    paths = get_growth_params_paths(country, char(state.simpaths_handoff_time));
end
