function loc = model_location(projection_start)
% MODEL_LOCATION  Repository paths shared by the UK macro pipeline and its exporters.
% Paths are relative to the model root and also apply inside a rebuild workspace.
    if nargin < 1
        projection_start = '';
    end
    handoff = resolve_projection_start(projection_start);
    if isempty(regexp(handoff, '^\d{4}q1$', 'once'))
        error('model_location:InvalidHandoff', 'A UK handoff must have the form YYYYq1.');
    end
    loc.repo_rel = 'input/input_processing/macromodel';
    loc.input_tree = fullfile('..', '..');
    loc.bundle_rel = fullfile('MacroModel', handoff);
    loc.population_workbook = fullfile(loc.input_tree, 'alignment_files', ...
                                       'align_popProjections.xlsx');
end
