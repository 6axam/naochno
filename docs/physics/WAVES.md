# Коливання, хвилі та звук

Analytic MVP: linear travelling waves, Gaussian pulse, coherent two-source superposition, fixed-end string eigenmodes, longitudinal air displacement, movable sensors with a ±ΣA signal graph. Units are SI, signal axes are metres and seconds. Wavefronts and signed displacement map are calculated from the current scene and simulation time, not decorative animations.

Water uses a nondispersive radial phase approximation with no radial attenuation; it is not a full water-wave PDE solution. Harmonic sources exist before t=0. String modes are ideal, lossless and constrained to integer harmonics. The air dots move longitudinally, while the sensor trace is a graph rather than an air trajectory. Boundaries, apertures/diffraction, Doppler, forced resonance and damping are not exposed without their solvers, as permitted by the MVP specification. The pulse has a fixed spatial width of 0.12 m.

Pure tests cover wavelength, phase superposition, nodes, bounded amplitude, validation, editable presets and reset. Android landscape/hardware touch validation is performed by the integrator after registration.

Integration: `new WaveLab()`, `new WaveUi()`, id `waves`.
