function folder = dsge_directory(bundle)
% A self-contained export takes precedence over a shared UK fit.
    folder = fullfile(fileparts(bundle), 'dsge');
    if isfile(fullfile(bundle, 'model_info.json')) || isfile(fullfile(bundle, 'policy_A.csv'))
        folder = bundle;
    end
end
