# Атоми та фотоелектричний ефект

Two supported constructors: a directed monochromatic beam and ideal photoelement (editable wavelength, intensity, work function, retarding voltage), and hydrogen energy-level transitions with spectrum/energy diagram. Three guided editable scenes compare threshold, hydrogen spectrum and intensity versus energy. Moving a photoelement out of the beam switches off illumination. With multiple beams, the nearest eligible source is used and this choice is documented in help.

Photoeffect uses Kmax=hc/λ−A above threshold and Ustop=Kmax/e. Ideal current density assumes one collected electron per incident photon; no surface losses, energy distribution, space-charge or detailed current-voltage curve. Electron dots are an explicitly schematic count indicator, not quantitative trajectories. Hydrogen uses the textbook 13.6-eV energy approximation; the cloud is not a classical orbit. Nearest-hydrogen association drives a spectrum/level diagram. Layout distances are apparatus positions, not atomic radii or wavelength to scale. Two-slit and Rutherford expansions are not exposed.

Tests cover 500 nm, 2-eV threshold, intensity invariance of electron energy, stopping potential, H-alpha wavelength, energy conservation, spatial beam eligibility, editing and reset. Integration: `new AtomicLab()`, `new AtomicUi()`, id `atomic`.
