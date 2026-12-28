function model_root = prepare_uk_workspace(work_root, projection_start)
% PREPARE_UK_WORKSPACE  Copy the UK build inputs into an isolated work directory.
% Run Stata in the returned folder's stata/ directory and MATLAB/Dynare from
% the returned folder. Generated data and bundles stay in the workspace.

    arguments
        work_root (1,:) char = ''
        projection_start (1,:) char = ''
    end

    setup_path();
    loc = model_location(projection_start);
    template = model_location();
    source_model = fileparts(mfilename('fullpath'));
    source_input = fileparts(fileparts(source_model));
    source_repo = fileparts(source_input);
    if isempty(work_root)
        work_parent = fullfile(source_repo, 'output', 'macro-rebuilds');
        if ~isfolder(work_parent)
            mkdir(work_parent);
        end
        work_root = tempname(work_parent);
    end
    if isfolder(work_root) || isfile(work_root)
        error('prepare_uk_workspace:WorkspaceExists', 'Choose a new work directory: %s', work_root);
    end
    mkdir(work_root);
    [~, info] = fileattrib(work_root);
    work_root = info.Name;

    model_root = fullfile(work_root, loc.repo_rel);
    mkdir(model_root);
    copyfile(fullfile(source_model, '*.m'), model_root);
    copyfile(fullfile(source_model, '*.mod'), model_root);
    for name = {'country_params', 'data', 'diagnostics', 'internal', 'tools'}
        copyfile(fullfile(source_model, name{1}), fullfile(model_root, name{1}));
    end

    work_stata = fullfile(model_root, 'stata');
    mkdir(work_stata);
    copyfile(fullfile(source_model, 'stata', '*.ado'), work_stata);
    copyfile(fullfile(source_model, 'stata', '*.do'), work_stata);
    copyfile(fullfile(source_model, 'stata', 'hicp_q_sa_uk.dta'), work_stata);

    workbook_folder = fullfile('input', 'alignment_files');
    mkdir(fullfile(work_root, workbook_folder));
    copyfile(fullfile(source_repo, workbook_folder, 'align_popProjections.xlsx'), ...
             fullfile(work_root, workbook_folder));
    % Seed the requested handoff with the fitted DSGE and calibrated parameters.
    bundle_folder = fullfile(work_root, 'input', loc.bundle_rel);
    mkdir(fileparts(bundle_folder));
    copyfile(fullfile(source_input, template.bundle_rel), bundle_folder);
    shared = dsge_directory(fullfile(source_input, template.bundle_rel));
    if isfolder(shared)
        copyfile(shared, fullfile(fileparts(bundle_folder), 'dsge'));
    end
end
