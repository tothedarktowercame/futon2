# refs/ -- sources for aif-equations.edn

Retrieved 2026-09-01 by claude-1 for the TN-edge review
(`holes/TN-edge-review-aif-wiring.md` §7). PDFs and extracted text are
**not committed** (see .gitignore); this index records what was fetched,
from where, and its checksum so the same file can be re-fetched and
verified. Equation numbers cited in the registry were read from these
files; where the text extraction garbled a formula, the registry says so.

| key | file | sha256 (first 16) | pages | source | access |
|---|---|---|---|---|---|
| buckley2017 | buckley2017.pdf | 44da91a454474f8a | 77 | https://arxiv.org/pdf/1705.09156 | arXiv preprint (open) |
| dacosta2020 | dacosta2020.pdf | 66bfbf026448835f | 36 | https://arxiv.org/pdf/2001.07203 | arXiv preprint (open) |
| friston2016 | friston2016.pdf | b798a2a3efeb66fd | 18 | https://europepmc.org/articles/PMC5167251?pdf=render | PMC (open; CC BY) |
| friston2017 | friston2017.pdf | c0f3c5f090f21e1b | 49 | https://www.fil.ion.ucl.ac.uk/~karl/Active%20Inference%20A%20Process%20Theory.pdf | author's page (Neural Computation is OA) |
| friston2018bmr | friston2018bmr.pdf | 4d55b4997dfcc28a | 32 | https://arxiv.org/pdf/1805.07092 | arXiv preprint (open) |
| kass1995 | kass1995.pdf | 08ac5292c9595325 | 23 | https://www.stat.cmu.edu/~kass/papers/bayesfactors.pdf | author's page; **scanned image PDF**, no text layer; Table 2 verified by eye (p. 777) |
| parr2022 | parr2022.pdf | f1ddb2efaf4f86f9 | 313 | https://www.math4wisdom.com/files/2022_Textbook-ActiveInference.pdf (mirror of the MIT Press open-access PDF `book_9780262369978.pdf`; located by wm-evidence, C453) | MIT Press OA (CC BY-NC-ND); direct.mit.edu and OAPEN refused automated fetch |
| maisto2022 | maisto2022.pdf | ea707a7f0fe8dd22 | 32 | https://arxiv.org/pdf/2210.13113 | arXiv preprint (open); Maisto, Donnarumma and Pezzulo, "Interactive inference: a multi-agent model of cooperative joint actions"; fetched 2026-10-05 by claude-2 for R11 |
| kaufmann2021 | kaufmann2021.pdf | 6576f942d74c8730 | 33 | https://arxiv.org/pdf/2104.01066 | arXiv preprint (open); Kaufmann, Gupta and Taylor, "An Active Inference Model of Collective Intelligence"; fetched 2026-10-05 by claude-2 for R11 |
| fritzliang2022 | fritzliang2022.pdf | 720103a21152884d | 35 | https://arxiv.org/pdf/2204.02284 | arXiv preprint (open); Fritz and Liang, "Free gs-monoidal categories and free Markov categories"; Def. 3.6 (left monogamy) at fritzliang2022.txt:505-520; fetched 2026-10-05 by claude-2 for the shared-state section of R11JointAction |
| goguen1999 | goguen1999.pdf | 2c1789c47de7fa05 | 39 | https://cseweb.ucsd.edu/~goguen/pps/as.pdf | author's page; Goguen, "An Introduction to Algebraic Semiotics, with Application to User Interface Design" (1999). **Text extraction garbled** (Type 3 fonts); Appendix B (pp. 31-34) read by eye on 2026-10-05 by claude-2 for CASCADE-SPEC-v3 |
| goguen2006 | goguen2006.pdf | 72ca3566275867c2 | 28 | https://cseweb.ucsd.edu/~goguen/pps/taspm.pdf | author's page; Goguen, "Mathematical Models of Cognitive Space and Time" (c. 2006). Extracts clean; the house/boat blends are Example 3 (pp. 7-8), emergent structure pp. 14-15 and 19, 3/2-colimits p. 24 |
| hesp2021 | hesp2021.xml | d89106c0243d30be | — | https://www.ebi.ac.uk/europepmc/webservices/rest/PMC8594962/fullTextXML (PMC8594962; doi:10.1162/neco_a_01341) | Europe PMC open access (JATS XML; the `?pdf=render` link served HTML); Hesp, Smith, Parr, Allen, Friston and Ramstead, "Deeply Felt Affect: The Emergence of Valence in Deep Active Inference", *Neural Computation* 33(2), 2021. Text by `~/notes/scripts/jats2txt.py`, which keeps overbars (`β̄`) from the MathML. Prior `β` set by a slower valence level: §3.3.2 (descending, hesp2021.txt:260-271), §3.3.3 (ascending, :274-282). Fetched 2026-10-22 by claude-2 for R20Run |

| tull2023 | tull2023.pdf | 1a6c0ab61942da89 | 41 | https://arxiv.org/pdf/2308.00861 (v1) | arXiv preprint, CC BY 4.0; Tull, Kleiner and St Clere Smithe, "Active Inference in String Diagrams: A Categorical Account of Predictive Processing and Free Energy" (2023). Policy models §3.3; hierarchical models §3.4 eq. 22; Pearl vs Jeffrey updating §4.2 Def. 21 (tull2023.txt:1143-1240); EFE Def. 36; plan Thm 39 eq. 52; VFE compositionality Thms 45-46 (VFE only; EFE not covered, footnote 9). Fetched 2026-11-25 by claude-14 for M-cascade-live-causal |
| millidge2021 | millidge2021.pdf | 5e272605372d1851 | — | https://arxiv.org/pdf/2004.08128v5 | arXiv preprint (arXiv licence); Millidge, Tschantz and Buckley, "Whence the expected free energy?", Neural Computation 33(2):447-482, 2021. FEF §4.1-4.2; EFE = FEF − info gain §4.3; FEEF §5. Fetched 2026-11-25 by claude-14 for M-cascade-live-causal |
| smithe2021 | smithe2021.pdf | d739234224a320ab | — | https://arxiv.org/pdf/2109.04461 | arXiv preprint; St Clere Smithe, "Compositional Active Inference I: Bayesian Lenses. Statistical Games". Lens composition of inversions; additive composite fitness Props 4.11, 4.13; free energy Def. 5.9-5.11; action deferred to a later paper. Fetched 2026-11-25 by claude-14 |
| parr2019gfe | parr2019gfe.xml | 9bdbeb97cd03ffea | — | https://www.ebi.ac.uk/europepmc/webservices/rest/PMC6848054/fullTextXML (doi:10.1007/s00422-019-00805-w) | Europe PMC open access, CC BY 4.0 (JATS XML; text by ~/notes/scripts/jats2txt.py); Parr and Friston, "Generalised free energy and active inference", Biol. Cybern. 113:495-513, 2019. GFE definition at parr2019gfe.txt:575-600. Fetched 2026-11-25 by claude-14 |
| jacobs2019 | jacobs2019.pdf | 005e231606275f13 | — | https://arxiv.org/pdf/1807.05609 | arXiv preprint; Jacobs, "The Mathematics of Changing one's Mind, via Jeffrey's or via Pearl's update rule", JAIR 2019. Correction vs improvement :75-95, :328-341; Pearl's rule commutes Prop. 4.3(3). Fetched 2026-11-25 by claude-14 |
Extraction: `pdftotext -layout <pdf> <txt>` (and `-raw` for the two-column
Friston 2016). Re-verify a file with `sha256sum`.

## External implementation cross-checks

Cloned outside this repository on 2026-09-01 for C463:

| implementation | source | revision | local checkout |
|---|---|---|---|
| pymdp | https://github.com/infer-actively/pymdp | `050519043922fcf16797aea1e24edadc8e789691` | `/home/joe/code/refs-external/pymdp` |
| SPM | https://github.com/spm/spm | `530ec5271b229c94369a85f651bc607e7e016c52` | `/home/joe/code/refs-external/spm` |

Both were depth-one clones. The SPM checkout is sparse at `toolbox/DEM`, which
contains the reviewed `spm_MDP_VB_X.m`.

**The extraction drops overbars, and Friston 2017 uses them to separate prior
from posterior.** `β` and `β̄` both come out as `β`, so eq. 2.7 reads
`β = β + (π − π₀)·G` in the text layer and looks like a self-assignment. It is
not: it is `β_posterior = β_prior + …`. Three lines settle it —
`friston2017.txt:339` `P(γ) = Γ(1, β̄)` (generative model, prior),
`:357` `Q(γ) = Γ(1, β)` (approximate posterior), and `:1711`
`ε_γ = (β̄ − β) + (π − π₀)·G`, whose first term is identically zero if the two
are one symbol. **Before trusting any equation in this text with two
same-named variables, check `:1711`** — and prefer the PDF for any formula the
registry is going to quote. Found 2026-09-01 when the collapsed β made a
sequencing question (worklist J4) look like a different question than it is.
| smith2022 | smith2022.html | adf90e68f47d1df9 | — | https://pmc.ncbi.nlm.nih.gov/articles/PMC8956124/ (doi:10.1016/j.jmp.2021.102632) | PMC open access; Smith, Friston and Whyte, "A step-by-step tutorial on active inference and its application to empirical data", J. Math. Psychol. 107:102632, 2022. Text from the HTML by tag-stripping (smith2022.txt). Learning with η and forgetting ω, applied after each trial: Eq. 34 (d) at smith2022.txt:622, Eq. 37 (a) nearby; ω = 1 is no forgetting and ω < 1 encodes a prior belief that the world is volatile (:626); the tutorial's own simulations use ω = 1 (:666). No update for C in this paper (searched). Fetched 2026-12-10 by claude-11 for R19 (learned C) |
| friston2017deep | friston2017deep.txt (from friston2017deep.mht, kept at ~/storage/c15/refs/) | 4616fcebd9bd396c (the .mht) | — | https://www.sciencedirect.com/science/article/pii/S0149763418302525 (saved page, supplied by Joe 2026-12-13; doi 10.1016/j.neubiorev.2018.04.004) | ScienceDirect open access (Creative Commons); Friston, Rosch, Parr, Price and Bowman, "Deep temporal models and active inference", Neurosci. Biobehav. Rev. 90 (July 2018) 486-501, marked Erratum: the republication of vol. 77 (June 2017) 388-402. **Equations are figures and were not extracted**; prose and Table 2 only |
| friston2017deep (pdf) | friston2017deep.pdf, friston2017deep.pdf.txt | 9cf927e2bbc151bf | 16 | University of Kent repository copy, supplied by Joe 2026-12-13 | the 2017 printing, Neurosci. Biobehav. Rev. 77:388-402. Fig. 2 (update equations) is legible and was read by eye. **The display equations of Appendix A (A.1 to A.9) are blank in this printing**; the 2018 republication restores them but they could not be recovered from the saved page |
| friston2018deep (pdf) | friston2018deep.pdf, friston2018deep.pdf.txt | 46367647b81282c6 | 16 | publisher's PDF, supplied by Joe 2026-12-13 | the 2018 republication, Neurosci. Biobehav. Rev. 90:486-501, doi 10.1016/j.neubiorev.2018.04.004. Appendix equations A.1-A.10 are printed (pp. 498-499) but are images: read them from the page, the .txt has blanks. A.3 (G for several outcome kinds: per-kind risk plus ambiguity, divided by M) is on p. 498. |
| moran1971 | moran1971.pdf (scanned, pages rotated, no text layer) | — | 6 | https://metameso.org/~joe/docs/TPMoran.pdf, named by Joe 2026-12-13 | T. P. Moran, "(Artificial, Intelligent) Architecture: Computers in Design", Architectural Record, March 1971, pp. 129-134. Figure 1, p. 133: "Cascade of 64 patterns (from the MSC report)", printed upside down relative to the original. Pattern rule "if C then A because P" on p. 131; patterns as productions on p. 132. |
| alexander1968-msc-cover | alexander1968-msc-cover.jpeg | — | 1 | https://christopher-alexander-ces-archive.org/project/bronx-multi-service-center/ , named by Joe 2026-12-13 | Cover of Alexander, Ishikawa, Silverstein, "A Pattern Language Which Generates Multi-Service Centers" (CES, 1968): the cascade drawing the right way up. One circle at the top, two at the bottom, arrows downward, circles in three shades. |
| friston2023ssl | friston2023ssl.pdf, friston2023ssl.txt | 018476faebf32b09 | — | https://arxiv.org/pdf/2311.10300 , fetched by claude-67 2026-12-27 | Friston, Da Costa, Tschantz et al., "Supervised structure learning", arXiv:2311.10300v1 (2023). For C11 (construction as a trial).
| smith2020structure | smith2020structure.pdf, smith2020structure.txt | f38c8590af601f8c | 24 | https://www.frontiersin.org/journals/computational-neuroscience/articles/10.3389/fncom.2020.00041/pdf , fetched by claude-67 2026-12-27 | Smith, Schwartenbeck, Parr, Friston, "An active inference approach to modeling structure learning: concept learning as an example case", Front. Comput. Neurosci. 14:41 (2020). For C11.
| friston2025reasoning | friston2025reasoning.pdf, friston2025reasoning.txt | f5a58e5e91650cb8 | 34 | https://arxiv.org/pdf/2512.21129 , fetched by claude-67 2026-12-27 | Friston, Da Costa, Tschantz, Heins, Buckley, Verbelen, Parr, "Active inference and artificial reasoning", arXiv:2512.21129. For C11 (active selection of models).
