# rundir.py: where a run's files are. A run is named by its directory (as tools/run_board.sh makes it) or by its dump.
import glob, os

def dump(run):
    """The JSON dump of a run: RUN itself when it is a file, else the .json beside the directory's session."""
    if os.path.isfile(run):
        return run
    for ses in sorted(glob.glob(os.path.join(run, '*.ses'))):
        j = ses[:-4] + '.json'
        if os.path.exists(j) and not os.path.basename(ses).startswith('tidied'):
            return j
    raise FileNotFoundError('no session with its dump in ' + run)

def name(run):
    """A short name for a run: its directory's."""
    return os.path.basename(os.path.normpath(run if os.path.isdir(run) else os.path.dirname(run)))

def sets(d):
    """The dumps of a perturbed set (bench.Perturb's output directory): BOARD__RUN.json."""
    return sorted(f for f in glob.glob(os.path.join(d, '*__*.json')))
