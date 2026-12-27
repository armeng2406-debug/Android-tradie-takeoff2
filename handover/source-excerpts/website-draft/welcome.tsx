import { useEffect, useRef, useState, type KeyboardEvent } from "react";
import { ArrowRight, ArrowUpRight, Check, FileText, Layers, ListChecks, Menu, Ruler, X } from "lucide-react";
import { BRAND } from "@/lib/brand";
import { LogoMark } from "@/components/marketing/brand-mark";
import { SignupForm } from "@/components/marketing/signup-form";
import { FeatureAccordion } from "@/components/marketing/feature-accordion";
import { getMarketingSignInPath } from "@/lib/public-welcome";
import "./welcome.css";

const MODES = [
  { id: "count", label: "Count", Icon: ListChecks },
  { id: "measure", label: "Measure", Icon: Ruler },
  { id: "materials", label: "Review materials", Icon: Layers },
] as const;
type Mode = (typeof MODES)[number]["id"];
const MARKS = [[200, 143], [370, 143], [510, 143], [200, 303], [360, 303], [510, 303]];

/** Scroll only changes presentation. Content and keyboard navigation remain available. */
function useScrollFade() {
  const rootRef = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const root = rootRef.current;
    if (!root) return;
    const panels = Array.from(root.querySelectorAll<HTMLElement>("[data-scroll-fade]"));
    const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)");
    let frame = 0;
    const clamp = (value: number) => Math.max(0, Math.min(1, value));
    function update() {
      frame = 0;
      const height = window.innerHeight;
      // Read all geometry before writing styles to avoid interleaved layout work.
      const values = panels.map(panel => {
        if (reducedMotion.matches || panel.contains(document.activeElement)) return 1;
        const bounds = panel.getBoundingClientRect();
        const previousOffset = (1 - Number(panel.style.getPropertyValue("--tt-fade") || 1)) * 18;
        const entering = clamp((height - (bounds.top - previousOffset)) / Math.min(160, height * .2));
        const leaving = clamp((bounds.bottom - previousOffset - Math.min(84, height * .12)) / Math.min(130, height * .18));
        return Math.min(entering, leaving);
      });
      panels.forEach((panel, index) => panel.style.setProperty("--tt-fade", values[index].toFixed(3)));
    }
    function schedule() { if (!frame) frame = window.requestAnimationFrame(update); }
    window.addEventListener("scroll", schedule, { passive: true });
    window.addEventListener("resize", schedule);
    root.addEventListener("focusin", schedule);
    root.addEventListener("focusout", schedule);
    reducedMotion.addEventListener("change", schedule);
    const observer = typeof ResizeObserver === "undefined" ? null : new ResizeObserver(schedule);
    observer?.observe(root);
    schedule();
    return () => {
      window.cancelAnimationFrame(frame);
      window.removeEventListener("scroll", schedule);
      window.removeEventListener("resize", schedule);
      root.removeEventListener("focusin", schedule);
      root.removeEventListener("focusout", schedule);
      reducedMotion.removeEventListener("change", schedule);
      observer?.disconnect();
      panels.forEach(panel => panel.style.removeProperty("--tt-fade"));
    };
  }, []);
  return rootRef;
}

/**
 * Retractable mobile navigation.
 *
 * The drawer owns three things a phone visitor needs and a desktop visitor
 * does not: an explicit open/close control, background scroll locking while
 * it is open, and focus that returns to the trigger when it closes. The
 * open state is kept in React so it survives re-renders, and the drawer is
 * unmounted from the tab order while closed.
 */
function useMobileNav() {
  const [open, setOpen] = useState(false);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const drawerRef = useRef<HTMLDivElement>(null);

  // Lock background scrolling while the drawer is open. The saved scroll
  // offset is restored on close so the page never jumps.
  useEffect(() => {
    if (!open) return;
    const { body } = document;
    const previousOverflow = body.style.overflow;
    const previousPaddingRight = body.style.paddingRight;
    const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth;
    body.style.overflow = "hidden";
    if (scrollbarWidth > 0) body.style.paddingRight = `${scrollbarWidth}px`;
    return () => {
      body.style.overflow = previousOverflow;
      body.style.paddingRight = previousPaddingRight;
    };
  }, [open]);

  // Escape closes the drawer and hands focus back to the trigger.
  useEffect(() => {
    if (!open) return;
    function onKeyDown(event: globalThis.KeyboardEvent) {
      if (event.key === "Escape") {
        setOpen(false);
        triggerRef.current?.focus();
      }
    }
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [open]);

  // Move focus into the drawer when it opens so keyboard users land inside.
  useEffect(() => {
    if (!open) return;
    const first = drawerRef.current?.querySelector<HTMLElement>("a, button");
    first?.focus();
  }, [open]);

  // A resize past the desktop breakpoint leaves the drawer state consistent.
  useEffect(() => {
    if (!open) return;
    const query = window.matchMedia("(min-width: 821px)");
    function onChange(event: MediaQueryListEvent) {
      if (event.matches) setOpen(false);
    }
    query.addEventListener("change", onChange);
    return () => query.removeEventListener("change", onChange);
  }, [open]);

  return { open, setOpen, triggerRef, drawerRef };
}

/**
 * Vector trace of the nested-T mark visible on the ad hero's shirt.
 *
 * It sits as a quiet background layer behind the hero photograph rather than
 * behind the headline, so the mark reads as a deliberate brand motif instead
 * of a smudge under the text.
 */
function ShirtMarkWatermark() {
  return <div className="tt-watermark" aria-hidden="true"><svg viewBox="0 0 480 540" preserveAspectRatio="xMidYMid meet">
    <g data-watermark-symbol transform="translate(45 0) scale(3)" fill="none" stroke="currentColor" strokeWidth="8" strokeLinecap="square" strokeLinejoin="miter">
      <path d="M18 18h94v24H74v40" />
      <path d="M18 42h30v88l26-26v-6" />
    </g>
  </svg></div>;
}

/**
 * Faded photographic backdrop for the hero.
 *
 * The photograph carries the atmosphere; the readable headline sits over the
 * dark left-hand third. A matte-black gradient does the fading so the copy
 * always clears the WCAG contrast bar regardless of the photo behind it.
 */
function HeroPhoto() {
  return <div className="tt-hero-photo" aria-hidden="true">
    <img
      src={`${import.meta.env.BASE_URL}brand/hero-tradie-plan.jpg`}
      alt=""
      width="2000"
      height="848"
      fetchPriority="high"
      decoding="async"
    />
    <span className="tt-hero-photo-fade" />
  </div>;
}

/** Subtle CAD measurement lines that sit over the hero photograph. */
function HeroMeasureLines() {
  return <svg className="tt-hero-measure" viewBox="0 0 1400 760" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
    <g fill="none" stroke="#d6be83" strokeWidth="1" opacity=".5">
      <path d="M120 690h300M120 676v28M270 678v24M420 676v28" />
      <path d="M980 120h300M980 106v28M1130 108v24M1280 106v28" />
      <path d="M1180 210v260M1166 210h28M1168 340h24M1166 470h28" />
    </g>
    <g fill="#d6be83" opacity=".55" fontFamily="system-ui,sans-serif" fontSize="13" letterSpacing="2">
      <text x="262" y="712" textAnchor="middle">6,000 mm</text>
      <text x="1122" y="98" textAnchor="middle">SET-OUT</text>
    </g>
  </svg>;
}

function SetoutBackdrop() {
  const points = [[465, 185], [715, 185], [1030, 185], [465, 515], [715, 515], [1030, 515]];
  return <div className="tt-setout-backdrop" aria-hidden="true"><svg viewBox="0 0 1400 760" preserveAspectRatio="xMidYMid slice">
    <defs><pattern id="setout-grid" width="32" height="32" patternUnits="userSpaceOnUse"><path d="M32 0H0v32" fill="none" stroke="#958b73" strokeWidth=".5" opacity=".24" /></pattern></defs>
    <rect width="1400" height="760" fill="#0b0b09" /><rect width="1400" height="760" fill="url(#setout-grid)" />
    <g transform="rotate(-7 780 360)">
      <g fill="none" stroke="#bbb6a7" strokeWidth="2">
        <path d="M360 110h810v490H360zM373 123h784v464H373zM590 123v190m0 70v204M855 123v190m0 70v204M373 360h145m72 0h195m70 0h302" strokeWidth="3" />
        <path d="M590 313h70a70 70 0 0 1-70 70M855 313h70a70 70 0 0 1-70 70M518 360v72a72 72 0 0 0 72-72" strokeWidth="1.2" />
        <path d="M402 154h120v53H402zM420 231h90v60h-90zM638 151h157v30H638zM651 207h133v82H651zM911 151h185v35H911zM933 207h125v99H933zM402 427h115v105H402zM650 450h145v76H650zM932 428h160v103H932z" strokeWidth="1.1" />
        <path d="M402 584h105M641 584h156M933 584h142M1149 201v90M368 222v77" strokeWidth="6" />
        <path d="M610 415h22v136h-22zM610 434h22m-22 19h22m-22 19h22m-22 19h22m-22 19h22m-22 19h22" strokeWidth="1" />
      </g>
      <g fill="none" stroke="#d1b77b" strokeWidth="1" opacity=".8">
        <path d="M322 110v490M312 110h20M312 360h20M312 600h20M360 74h810M360 64v20M590 64v20M855 64v20M1170 64v20M360 641h810M360 631v20M715 631v20M1170 631v20" />
        <path d="M465 35v640M715 35v640M1030 35v640M300 185h900M300 515h900" strokeDasharray="6 9" opacity=".7" />
      </g>
      <g fill="#d1c5ab" fontFamily="system-ui,sans-serif" fontSize="13" letterSpacing="1.5">
        <text x="462" y="56">A</text><text x="712" y="56">B</text><text x="1027" y="56">C</text>
        <text x="472" y="96">2,300</text><text x="716" y="96">2,650</text><text x="1004" y="96">3,150</text>
        <text x="760" y="667" textAnchor="middle">ILLUSTRATED REFERENCE DIMENSIONS · mm</text>
        <text x="1250" y="120">N</text><path d="M1255 176v-44m-8 12 8-12 8 12" fill="none" stroke="currentColor" strokeWidth="1.5" />
      </g>
      <g fill="none" stroke="#d6be83" strokeWidth="2.5"><path d="M465 185H1030v330H465z" strokeDasharray="11 7" />
        {points.map(([x, y], index) => <g key={index}><circle cx={x} cy={y} r="10" fill="#14130e" /><path d={`M${x - 19} ${y}h38M${x} ${y - 19}v38`} /><text x={x + 24} y={y - 17} fill="#dfc98e" stroke="none" fontFamily="system-ui,sans-serif" fontSize="16" fontWeight="700">P0{index + 1}</text></g>)}
      </g>
    </g>
  </svg></div>;
}

function PlanConcept() {
  const [mode, setMode] = useState<Mode>("count");
  function moveTab(event: KeyboardEvent<HTMLButtonElement>, index: number) {
    let next = index;
    if (event.key === "ArrowRight") next = (index + 1) % MODES.length;
    else if (event.key === "ArrowLeft") next = (index + MODES.length - 1) % MODES.length;
    else if (event.key === "Home") next = 0;
    else if (event.key === "End") next = MODES.length - 1;
    else return;
    event.preventDefault();
    setMode(MODES[next].id);
    document.getElementById(`concept-tab-${MODES[next].id}`)?.focus();
  }
  return <figure className="tt-showcase" data-scroll-fade>
    <div className="tt-showcase-top"><span><FileText size={15} aria-hidden="true" /> The drawing is your workspace</span><span className="tt-example-tag">Illustrated example</span></div>
    <div className="tt-concept-tabs" role="tablist" aria-label="Explore the illustrated workflow">
      {MODES.map(({ id, label, Icon }, index) => <button key={id} id={`concept-tab-${id}`} type="button" role="tab"
        aria-selected={mode === id} aria-controls="concept-panel" tabIndex={mode === id ? 0 : -1}
        onClick={() => setMode(id)} onKeyDown={event => moveTab(event, index)}><Icon size={16} aria-hidden="true" />{label}</button>)}
    </div>
    <div id="concept-panel" role="tabpanel" aria-labelledby={`concept-tab-${mode}`} className="tt-concept-panel" tabIndex={0}>
      <svg viewBox="0 0 700 430" role="img" aria-label={mode === "count" ? "Illustrated floor plan with six numbered example marks" : mode === "measure" ? "Illustrated floor plan with an example six metre reference" : "Illustrated floor plan with example marks and a measured run"}>
        <defs><pattern id="plan-dots" width="22" height="22" patternUnits="userSpaceOnUse"><circle cx="1" cy="1" r=".8" fill="#3d3b32" /></pattern></defs>
        <rect width="700" height="430" fill="#111210" /><rect width="700" height="430" fill="url(#plan-dots)" />
        <g fill="#1a1b16" stroke="#a49c89" strokeWidth="1.4">
          <rect x="140" y="86" width="410" height="260" rx="2" /><rect x="150" y="96" width="390" height="240" />
          <path d="M285 96v83m0 54v103M435 96v83m0 54v103M150 218h85m50 0h104m46 0h105" />
          <path d="M285 179a54 54 0 0 0 54 54m-54-54 54 54M435 179a54 54 0 0 0 54 54m-54-54 54 54" fill="none" strokeWidth="1" />
          <rect x="169" y="113" width="69" height="14" rx="3" /><rect x="312" y="113" width="71" height="14" rx="3" />
          <rect x="461" y="112" width="57" height="32" rx="6" /><rect x="466" y="264" width="52" height="47" rx="6" />
          <path d="M170 271h68v44h-68zM315 276h67v37h-67z" />
          <path d="M171 346h62M317 346h67M469 346h48" stroke="#d0c5ab" strokeWidth="4" />
        </g>
        <g fill="#c1b69c" fontSize="11" fontFamily="system-ui,sans-serif" letterSpacing="1.2"><text x="176" y="195">SPACE 01</text><text x="320" y="195">SPACE 02</text><text x="459" y="195">SPACE 03</text></g>
        {mode !== "measure" && <g>{MARKS.map(([x, y], index) => <g key={index}><circle cx={x} cy={y} r="12" fill="#c6aa72" stroke="#11120f" strokeWidth="3" /><text x={x} y={y + 4} textAnchor="middle" fill="#17140f" fontSize="10" fontFamily="system-ui,sans-serif" fontWeight="800">{index + 1}</text></g>)}</g>}
        {mode !== "count" && <g fill="none" stroke="#c6aa72" strokeWidth="3"><path d="M180 317v-90h330" strokeDasharray="7 5" /><circle cx="180" cy="317" r="5" fill="#c6aa72" /><circle cx="510" cy="227" r="5" fill="#c6aa72" /></g>}
        <g stroke="#9c927b" fill="none" strokeWidth="1"><path d="M140 55h410M140 47v16m410-16v16" /></g>
        <text x="345" y="46" textAnchor="middle" fill="#c0b597" fontSize="12" fontFamily="system-ui,sans-serif">6,000 mm reference · example only</text>
      </svg>
      <div className="tt-concept-result" role="status" aria-live="polite">
        <span className="tt-result-icon">{mode === "count" ? <ListChecks size={21} /> : mode === "measure" ? <Ruler size={21} /> : <Layers size={21} />}</span>
        <div><strong>{mode === "count" ? "Every mark has a place." : mode === "measure" ? "Measure against a known reference." : "Keep the source with the quantity."}</strong>
          <span>{mode === "count" ? "Six example marks, numbered on the drawing." : mode === "measure" ? "Check the scale before measuring a run." : "Counts, measured runs and assumptions stay distinct."}</span></div>
        <Check size={17} aria-hidden="true" className="tt-result-check" />
      </div>
    </div>
    <figcaption>Workflow illustration. Explore the idea; this is not a live product screen.</figcaption>
  </figure>;
}

const QUESTIONS = [
  { q: "When can I use it?", a: `${BRAND.name} is in development. Public access and a release date have not been announced. Launch updates are free and involve no purchase.` },
  { q: "Is it only for plumbers?", a: `It is being developed for ${BRAND.audience.toLowerCase()}, including building, concrete, carpentry, landscaping and plumbing workflows. Supported features will be stated clearly as each workflow is validated.` },
  { q: "Will it count everything automatically?", a: "Automatic recognition is still experimental. Manual counts, checked scale references and human review remain part of the workflow. Proposed matches need review; general visual room recognition is not a released capability." },
  { q: "What about pricing?", a: "Product pricing has not been finalised. Joining the launch-updates list is free and creates no commitment. Your estimating rates remain yours." },
  { q: "How can I follow the progress?", a: "Read the build update on this page and explore the illustrated workflow. Email launch updates will open here when they are ready. The signup form stays closed until contact details and storage are in place; it confirms success only after a signup is saved." },
];

// The three workflow steps double as expanding feature sections, so a visitor
// can open one step and read the detail without leaving the page.
const FEATURES = [
  {
    id: "plan",
    step: "01",
    title: "Make the plan your workspace.",
    summary: "Open the relevant sheet and check a known dimension before measuring.",
    detail: "Bring the drawing you are actually quoting into the same view as your counts and runs. Set out the sheet, confirm a reference dimension against something you trust, and only then start measuring. Everything you record stays attached to the page it came from, so the drawing is never a separate tab you have to remember to check.",
    points: ["Sheet and scale reference kept in view", "Reference dimension checked before measuring", "Every quantity stays tied to its source sheet"],
  },
  {
    id: "quantities",
    step: "02",
    title: "Keep every quantity in view.",
    summary: "Mark items, trace runs and correct the details on the page they came from.",
    detail: "Count items straight onto the drawing, trace a run to measure it, and keep measured quantities separate from allowances. Where automatic recognition proposes a match, you review it and correct it in place. The mark, the number and the reason for it stay visible together, so a quantity you are not sure about is obvious before it reaches a quote.",
    points: ["Counts, measured runs and assumptions kept distinct", "Proposed matches always reviewed by you", "Corrections happen on the drawing, not in a separate list"],
  },
  {
    id: "materials",
    step: "03",
    title: "Carry the evidence forward.",
    summary: "Review the material list and its sources before exporting quantities as CSV.",
    detail: "Turn the work you have reviewed into a material list you can take away. Each line keeps a pointer back to the mark or run behind it, so the list can be checked rather than trusted blindly. Export quantities as CSV when you are ready, and keep your own rates and pricing decisions outside the tool.",
    points: ["Material list linked back to its source", "Quantities exported as CSV", "Your rates, allowances and pricing stay yours"],
  },
] as const;


export default function WelcomePage() {
  const pageRef = useScrollFade();
  const nav = useMobileNav();
  useEffect(() => { document.title = `${BRAND.name} — ${BRAND.tagline}`; }, []);
  return <div className="welcome-page tt-refresh" ref={pageRef}>
    <a className="tt-skip" href="#welcome-main">Skip to content</a>
    <header className="tt-header"><div className="tt-wrap tt-header-inner">
      <a className="tt-brand" href={BRAND.logoHref} aria-label={`${BRAND.name} home`}><LogoMark size={32} /><span>{BRAND.name}</span></a>
      <nav className="tt-desktop-nav" aria-label="Main navigation"><a href="#how-it-works">How it works</a><a href="#status">The build</a><a href="#faq">FAQ</a><a href={getMarketingSignInPath(import.meta.env.BASE_URL)} data-testid="marketing-signin-top">Sign in<ArrowUpRight size={14} aria-hidden="true" /></a></nav>
      <a className="tt-mobile-signin" href={getMarketingSignInPath(import.meta.env.BASE_URL)} data-testid="marketing-signin-mobile">Sign in</a>
      <a className="tt-button tt-button-small tt-header-cta" href="#status" data-testid="marketing-follow-top">The build<ArrowRight size={15} aria-hidden="true" /></a>
      <button
        type="button"
        className="tt-menu-toggle"
        aria-expanded={nav.open}
        aria-controls="tt-mobile-nav"
        aria-label={nav.open ? "Close menu" : "Open menu"}
        data-testid="marketing-menu-toggle"
        ref={nav.triggerRef}
        onClick={() => nav.setOpen(!nav.open)}
      >
        {nav.open ? <X size={22} aria-hidden="true" /> : <Menu size={22} aria-hidden="true" />}
      </button>
    </div>
    <div
      id="tt-mobile-nav"
      ref={nav.drawerRef}
      className="tt-mobile-nav"
      data-open={nav.open ? "true" : "false"}
      data-testid="marketing-mobile-nav"
      hidden={!nav.open}
    >
      <nav className="tt-mobile-nav-list" aria-label="Mobile navigation">
        <a href="#how-it-works" onClick={() => nav.setOpen(false)}>How it works</a>
        <a href="#status" onClick={() => nav.setOpen(false)}>The build</a>
        <a href="#faq" onClick={() => nav.setOpen(false)}>FAQ</a>
        <a href={getMarketingSignInPath(import.meta.env.BASE_URL)} data-testid="marketing-signin-drawer" onClick={() => nav.setOpen(false)}>Sign in<ArrowUpRight size={15} aria-hidden="true" /></a>
      </nav>
      <a className="tt-button tt-mobile-nav-cta" href="#status" data-testid="marketing-follow-drawer" onClick={() => nav.setOpen(false)}>Follow the build<ArrowRight size={16} aria-hidden="true" /></a>
    </div>
    </header>
    <main id="welcome-main">
      <section className="tt-hero-new"><HeroPhoto /><HeroMeasureLines /><ShirtMarkWatermark /><div className="tt-wrap tt-hero-inner">
        <div className="tt-hero-copy" data-scroll-fade><div className="tt-hero-primary"><p className="tt-eyebrow"><span aria-hidden="true" />{BRAND.statusLabel} · For builders and trades</p>
          <h1>The whole takeoff.<br /><span>Right on the plan.</span></h1>
          <p className="tt-lead">Bring your drawings, counts and measured runs into one clear workspace. Review the quantities behind your next quote, with the plan always in view.</p></div>
          <div className="tt-hero-actions"><a className="tt-button" href="#status" data-testid="marketing-follow-hero">Follow the build<ArrowRight size={18} aria-hidden="true" /></a><a className="tt-text-link" href="#how-it-works">Explore the workflow<ArrowUpRight size={16} aria-hidden="true" /></a></div>
          <p className="tt-quiet">In development. Explore the idea and see what we are working on.</p>
        </div>
      </div></section>
      <section className="tt-hero-showcase"><div className="tt-wrap">
        <PlanConcept />
        <div className="tt-audience" data-scroll-fade><span>Being built for people who build.</span><p>Builders<span>·</span>Concrete &amp; formwork<span>·</span>Carpentry<span>·</span>Landscaping<span>·</span>Plumbing</p></div>
      </div></section>
      <section id="how-it-works" className="tt-section-new tt-wrap"><div className="tt-section-heading" data-scroll-fade><p className="tt-kicker">From the first mark to the material list</p><h2>A clearer way through<br />your next takeoff.</h2><p>The workflow we are building keeps the drawing and the work together. Open a step to see what it involves.</p></div>
        <FeatureAccordion
          className="tt-feature-accordion"
          label="Workflow steps"
          storageKey="tradie-takeoff.welcome.features.v1"
          defaultOpenIds={["plan"]}
          items={FEATURES.map(feature => ({
            id: feature.id,
            title: feature.title,
            body: <>
              <p className="tt-feature-summary">{feature.summary}</p>
              <p className="tt-feature-detail">{feature.detail}</p>
              <ul className="tt-feature-points">{feature.points.map(point => <li key={point}>{point}</li>)}</ul>
            </>,
          }))}
        />
        <div className="tt-feature-cta" data-scroll-fade>
          <a className="tt-button" href="#status" data-testid="marketing-follow-features">Follow the build<ArrowRight size={18} aria-hidden="true" /></a>
          <a className="tt-text-link" href="#how-it-works">See the illustrated workflow<ArrowUpRight size={16} aria-hidden="true" /></a>
        </div>
      </section>
      <section className="tt-setout-story"><SetoutBackdrop /><div className="tt-wrap tt-setout-story-content"><div data-scroll-fade><p className="tt-kicker">From the drawing to the site</p><h2>The plan behind<br />every point.</h2><p>The set-out workflow we are developing brings reference points, dimensions and marked locations back to the drawing.</p><span className="tt-setout-caption">Set-out concept · illustrated example</span></div></div></section>
      <section className="tt-benefits"><div className="tt-wrap tt-benefits-grid"><div data-scroll-fade><p className="tt-kicker">The details matter</p><h2>Your judgement.<br />A better place for it.</h2><p>Keep the information you need close to the work you are reviewing.</p></div><div className="tt-benefit-list">
        <article data-scroll-fade><ListChecks size={22} aria-hidden="true" /><div><h3>Check the mark behind the number.</h3><p>Review counts and measured runs in their drawing context. Make assumptions visible.</p></div></article>
        <article data-scroll-fade><FileText size={22} aria-hidden="true" /><div><h3>Find the source behind the answer.</h3><p>Pocket Tradesman is being developed around project documents, evidence and clear limits.</p></div></article>
        <article data-scroll-fade><Layers size={22} aria-hidden="true" /><div><h3>Keep your rates and decisions yours.</h3><p>Separate measured quantities from allowances and pricing. Review before ordering.</p></div></article>
      </div></div></section>
      <section id="status" className="tt-wrap tt-build-status" aria-labelledby="build-status-heading">
        <div className="tt-build-update" data-scroll-fade>
          <p className="tt-kicker">Follow the build</p><h2 id="build-status-heading">A clearer takeoff.<br />One checked step at a time.</h2>
          <p className="tt-build-intro">Tradie Takeoff is in development for builders and trades. Here is where the work stands.</p>
          <div className="tt-build-grid">
            <article><span className="tt-step-label">In development</span><h3>From plans to quantities.</h3><p>Plan viewing, checked scale references, counts, measured runs, material lists and CSV exports.</p></article>
            <article><span className="tt-step-label">Being tested</span><h3>Work you can review.</h3><p>Saving and reopening project work, phone workflows, recognition and proposed routing. Outputs need your review.</p></article>
            <article><span className="tt-step-label">Before public release</span><h3>Prove it on real jobs.</h3><p>Finish integration and device checks, state the supported scope clearly, then announce access. No release date is set.</p></article>
          </div>
          <p className="tt-build-note">Voice-driven routing and supplier requests shown in concept demonstrations are planned features. They are not available to use today.</p>
          <a className="tt-text-link" href="#how-it-works">Explore the illustrated workflow<ArrowUpRight size={16} aria-hidden="true" /></a>
        </div>
      </section>
      <section id="faq" className="tt-section-new tt-wrap tt-faq-grid"><div data-scroll-fade><p className="tt-kicker">A few useful answers</p><h2>Before you<br />join the build.</h2></div><div>
        <FeatureAccordion
          className="tt-faq-accordion"
          label="Frequently asked questions"
          storageKey="tradie-takeoff.welcome.faq.v1"
          items={QUESTIONS.map(({ q, a }) => ({ id: q.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/(^-|-$)/g, ""), title: q, body: <p>{a}</p> }))}
        />
      </div></section>
      <section id="get-updates" className="tt-signup-section"><div className="tt-wrap tt-signup-grid"><div data-scroll-fade><p className="tt-kicker">Email launch updates</p><h2>Your next takeoff<br />starts with a plan.</h2><p>When signup is available here, you can choose to hear real launch news from {BRAND.name}.</p><span className="tt-signup-note"><Check size={16} aria-hidden="true" />Free and voluntary when open. No access promise.</span></div><div className="tt-signup-card"><SignupForm /></div></div></section>
    </main>
      <footer className="tt-footer-new"><div className="tt-wrap"><div className="tt-footer-top"><a className="tt-brand" href={BRAND.logoHref}><LogoMark size={30} /><span>{BRAND.name}</span></a><p>{BRAND.tagline}</p><nav aria-label="Footer navigation"><a href="#how-it-works">Workflow</a><a href="#faq">FAQ</a><a href={getMarketingSignInPath(import.meta.env.BASE_URL)} data-testid="marketing-signin-footer">Sign in</a>{BRAND.privacyUrl && <a href={BRAND.privacyUrl} rel="noopener noreferrer">Privacy</a>}{BRAND.contactEmail && <a href={`mailto:${BRAND.contactEmail}`}>Contact</a>}</nav></div><div className="tt-footer-bottom"><span>{BRAND.statusLabel} · Working name</span><p>Illustrations show the intended workflow. Outputs require review. No release date or product pricing announced.</p></div></div></footer>
  </div>;
}


