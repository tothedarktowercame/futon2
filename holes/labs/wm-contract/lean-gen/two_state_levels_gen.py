from fractions import Fraction as F
import math
def q(x):
    x=F(x)
    return f"({x.numerator} / {x.denominator})" if x.denominator!=1 else (f"({x.numerator})" if x<0 else f"{x.numerator}")
def r6(x): return F(round(x*10**6),10**6)
def v2(a,b): return f"v2 {q(a)} {q(b)}"
A2=[[F(3,4),F(1,4)],[F(1,4),F(3,4)]]
link=[[F(9,10),F(1,10)],[F(1,5),F(4,5)]]
def gen(name,D2,dCounts=(1,1),linkrec=None,Kmod=None,doc=''):
    linkrec=linkrec or link
    # upper prediction
    pred=[sum(A2[s][o]*D2[s] for s in range(2)) for o in range(2)]
    d1=[sum(link[o][s]*pred[o] for o in range(2)) for s in range(2)]
    x=d1[:]  # lower belief = prior (one outcome)
    K=[[sum(A2[s2][o]*link[o][s1] for o in range(2)) for s1 in range(2)] for s2 in range(2)]
    Krec=[row[:] for row in K]
    if Kmod: Krec[Kmod[0]][Kmod[1]]+=Kmod[2]
    logK=[[r6(math.log(Krec[a][b])) for b in range(2)] for a in range(2)]
    lik=[r6(math.exp(sum(float(x[b])*math.log(Krec[a][b]) for b in range(2)))) for a in range(2)]
    ev=sum(lik[s]*D2[s] for s in range(2))
    b=[r6(lik[s]*D2[s]/ev) for s in range(2)]
    lev=r6(math.log(ev))
    ell=[sum(link[o][s]*x[s] for s in range(2)) for o in range(2)]
    out=[]
    out.append(f'''
/-- The lower step of `{name}`: two states, one outcome, handed its first-state belief. -/
def {name}LowerStep : QStepRecord 1 2 1 1 0 where
  step := 0
  A := fun _ _ => 1
  B := fun _ s s' => if s = s' then 1 else 0
  D := {v2(*d1)}
  W := fun _ _ => 0
  C := fun _ _ => 1
  E := fun _ => ⟨1, .computed⟩
  logE := fun _ => 0
  beta0 := 1
  policy := fun _ k => k.elim0
  obs := 0
  priorUnder := fun _ => some ({v2(*d1)})
  FBefore := fun _ => some 0
  logEvidence := fun _ => some 0
  belief := fun _ => some ({v2(*d1)})
  F := fun _ => ⟨some 0, .computed⟩
  risk := fun _ => ⟨0, .computed⟩
  ambiguity := fun _ => ⟨0, .computed⟩
  novelty := fun _ => ⟨0, .computed⟩
  G := fun _ => 0
  logPosterior := fun _ => some 0
  posterior := fun _ => 1
  logPrior := fun _ => some 0
  policyPrior := fun _ => 1
  beta := 1
  stateEstimate := {v2(*d1)}
  action := none
  handedDown := none
  handedFirst := some fun _ => 1

/-- The lower trial of `{name}`. -/
def {name}Lower : QTrialRecord 1 2 1 1 0 where
  stop := 0
  step := fun _ => some {name}LowerStep
  rcv := fun _ => some (.said 0)
  logs := fun _ => ⟨fun _ _ => 0, fun _ _ => 0, fun _ _ _ => 0⟩
  smoothed := fun _ => some ({v2(*x)})
  etaA := 1
  etaC := 1
  etaE := 1
  omegaA := 1
  omegaC := 1
  omegaD := 1
  omegaE := 1
  testValue := fun _ => some 0
  testBound := 0
  aBefore := fun _ _ => 1
  aAfter := fun s _ => {v2(1+x[0],1+x[1])} s
  cBefore := fun _ => 1
  cAfter := fun _ => 2
  dBefore := fun _ => 1
  dAfter := {v2(1+x[0],1+x[1])}
  eBefore := fun _ => 1
  eAfter := fun _ => 2
  dHanded := some ({v2(*d1)})

/-- The upper step of `{name}`: two states, two outcomes. -/
def {name}UpperStep : QStepRecord 1 2 2 1 0 where
  step := 0
  A := fun s => if s = 0 then {v2(*A2[0])} else {v2(*A2[1])}
  B := fun _ s s' => if s = s' then 1 else 0
  D := {v2(*D2)}
  W := fun _ _ => 0
  C := fun _ _ => 1 / 2
  E := fun _ => ⟨1, .computed⟩
  logE := fun _ => 0
  beta0 := 1
  policy := fun _ k => k.elim0
  obs := 0
  priorUnder := fun _ => some ({v2(*D2)})
  FBefore := fun _ => some 0
  logEvidence := fun _ => some {q(lev)}
  belief := fun _ => some ({v2(*b)})
  F := fun _ => ⟨some {q(-lev)}, .computed⟩
  risk := fun _ => ⟨0, .computed⟩
  ambiguity := fun _ => ⟨0, .computed⟩
  novelty := fun _ => ⟨0, .computed⟩
  G := fun _ => 0
  logPosterior := fun _ => some 0
  posterior := fun _ => 1
  logPrior := fun _ => some 0
  policyPrior := fun _ => 1
  beta := 1
  stateEstimate := {v2(*b)}
  action := none
  handedDown := none
  handedFirst := some ({v2(*pred)})

/-- The upper trial of `{name}`: it read what the lower trial passed up. -/
def {name}Upper : QTrialRecord 1 2 2 1 0 where
  stop := 0
  step := fun _ => some {name}UpperStep
  rcv := fun _ => some (.soft 2
    (fun s => if s = 0 then {v2(*Krec[0])} else {v2(*Krec[1])})
    (fun s => if s = 0 then {v2(*logK[0])} else {v2(*logK[1])})
    ({v2(*x)}) ({v2(*lik)}) ({v2(*ell)}))
  logs := fun _ => ⟨fun s o => if s = o then {q(r6(math.log(0.75)))} else {q(r6(math.log(0.25)))}, fun _ _ => {q(r6(math.log(0.5)))}, fun _ _ _ => 0⟩
  smoothed := fun _ => some ({v2(*b)})
  etaA := 1
  etaC := 1
  etaE := 1
  omegaA := 1
  omegaC := 1
  omegaD := 1
  omegaE := 1
  testValue := fun _ => some 0
  testBound := 0
  aBefore := fun s => if s = 0 then v2 3 1 else v2 1 3
  aAfter := fun s => if s = 0 then {v2(3+ell[0]*b[0],1+ell[1]*b[0])} else {v2(1+ell[0]*b[1],3+ell[1]*b[1])}
  cBefore := fun _ => 1
  cAfter := {v2(1+ell[0],1+ell[1])}
  dBefore := {v2(*dCounts)}
  dAfter := {v2(dCounts[0]+b[0],dCounts[1]+b[1])}
  eBefore := fun _ => 1
  eAfter := fun _ => 2
  dHanded := some ({v2(*D2)})

/-- The two-level record `{name}`{doc}. -/
def {name} : two2.QRec where
  upper := {name}Upper
  lower := fun _ => some {name}Lower
  link := fun o => if o = 0 then {v2(*linkrec[0])} else {v2(*linkrec[1])}
  passed := fun _ => some ({v2(*x)})
''')
    return "".join(out)
if __name__=="__main__":
    half=(F(1,2),F(1,2))
    print(gen("rec",half,doc=": the upper level starts from its own counts' prior (1/2, 1/2)"))
    print(gen("recOther",(F(1,4),F(3,4)),doc=": every number follows from the upper level starting at (1/4, 3/4), while its first-state counts are (1, 1)"))
    print(gen("recLink",half,linkrec=[[F(4,5),F(1,5)],[F(1,5),F(4,5)]],doc=": as `rec`, with the link's first row recorded as (4/5, 1/5) where the numbers come from (9/10, 1/10)"))
    print(gen("recKernel",half,Kmod=(0,0,F(1,10)),doc=": the upper trial is consistent in itself with a kernel whose first entry is 1/10 more than the link gives; its logarithms, stored likelihood, belief and counts follow from that kernel"))
