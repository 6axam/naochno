# Ядерна фізика: статистика розпаду

Independent Bernoulli ensemble decay, p = −expm1(−ln(2) Δt/T½), with a reproducible Park–Miller PRNG state saved in the scene. Actual count, analytical mean, instantaneous expected activity λN and last-step random event count have separate displays/plots. Plot x is display seconds; physical time follows the explicitly editable scale factor. Up to four ensembles, each at most 10,000 nuclei; the on-field dot map is an explicitly scaled aggregate, not individually tracked nuclei. No negative counts, dt > 0.1 display seconds rejected, configuration changes reset that specimen's sampled ensemble.

Tabulated half-lives use rounded SI values from [IAEA SSG-26 (2012), Appendix II, Table I.1](https://nucleus.iaea.org/sites/nss-oui/Published%20Chunks/m_90476d00-8869-4813-845d-ede86bec015d/c_e1473c89-e86d-4e40-b7eb-10bb37657ff1__1_0.Html): Co-60 1.662×10⁸ s; C-14 1.807×10¹¹ s. These are teaching-table values, not a latest evaluated nuclear-data library. Daughter cascades are not simulated. The α/β⁻/γ nucleus card checks only charge/nucleon-number balances and never predicts a stable isotope or actual decay channel. Shield cards provide qualitative labels only: no attenuation, dose, transport, material/geometry optimization or criticality model. Fission/fusion are not exposed.

Three editable presets: half-life ensemble, isotope comparison, radiation bookkeeping. Tests cover expected half/quarter populations, statistical tolerance, seeded replay, nonnegative counts, saved-state continuation, edits/reset and charge/nucleon conservation.

Integration: `new NuclearLab()`, `new NuclearUi()`, id `nuclear`.
