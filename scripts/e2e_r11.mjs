import { chromium } from '../target/r11-tools/node_modules/playwright-core/index.mjs';
import fs from 'node:fs';
import path from 'node:path';
import assert from 'node:assert/strict';
// Exclusivement sur une instance vierge de demo_r11.py. Un compte par rôle et contexte.
const work = path.resolve(process.argv[3] || '.');
assert.ok(
  path.basename(work).startsWith('stageflow-demo-') && fs.existsSync(path.join(work, 'demo.mv.db')),
  'Dossier de démonstration attendu',
);
const retry = process.argv[2] === 'relance';
assert.ok(['principal', 'relance', 'gestion', 'reprise'].includes(process.argv[2]));
const api = 'http://127.0.0.1:18081',
  web = 'http://127.0.0.1:5175';
const pass = 'DemoR11-test-2026',
  run = process.argv[2],
  student = 'lea' + run + '@example.test',
  company = 'web' + run + '@example.test',
  admin = 'admin-r11@example.test';
const title = 'Développement ' + run;
const browser = await chromium.launch({
  channel: 'chrome',
  headless: true,
  args: ['--disable-background-networking'],
});
const errors = [],
  calls = [],
  checks = [];
const log = (t) => {
  checks.push(t);
  console.log('OK', t);
};
let current;
async function tab() {
  const p = await (
    await browser.newContext({
      baseURL: web,
      viewport: { width: 1280, height: 900 },
      acceptDownloads: true,
    })
  ).newPage();
  p.setDefaultTimeout(8000);
  p.on('pageerror', (e) => errors.push(e.message));
  p.on('console', (m) => {
    if (m.type() === 'error') errors.push(m.text().slice(0, 120));
  });
  p.on('response', (r) => {
    if (r.url().startsWith(api)) {
      const s = r.request().method() + ' ' + new URL(r.url()).pathname + ' ' + r.status();
      calls.push(s);
      if (r.status() >= 400) errors.push(s);
    }
  });
  await p.route('**/*', (r) =>
    /^(http:\/\/127\.0\.0\.1:(5175|18081)\/|data:|blob:)/.test(r.request().url())
      ? r.continue()
      : r.abort(),
  );
  return p;
}
const goto = async (p, url) => {
  current = p;
  await p.goto(url);
  await p.locator('#root > *').first().waitFor();
};
const tx = (p, t) => p.getByText(t, { exact: true }).first();
const click = async (p, t) => {
  current = p;
  await tx(p, t).click();
};
const submit = (p) => p.locator('form button[type=submit]:visible').last().click();
const confirm = (p) => p.locator('dialog[open] .modal-actions button:last-child').click();
async function layouts(p, name) {
  for (const width of [390, 768, 1280, 1920]) {
    await p.setViewportSize({ width, height: width === 390 ? 844 : 960 });
    await p.waitForTimeout(100);
    const problem = await p.evaluate(() => {
      const d = document.querySelector('dialog[open]');
      if (document.documentElement.scrollWidth > innerWidth + 1)
        return 'page ' + document.documentElement.scrollWidth;
      if (
        d &&
        (d.offsetWidth > innerWidth + 1 ||
          d.offsetHeight > innerHeight + 1 ||
          d.scrollWidth > d.clientWidth + 1)
      )
        return 'dialog';
      return [...document.querySelectorAll('button,.nav-link')]
        .filter((b) => b.clientWidth && b.scrollWidth > b.clientWidth + 2)
        .map((b) => b.innerText)
        .join('|');
    });
    if (problem) errors.push(name + width + ' ' + problem);
    await p.screenshot({ path: path.join(work, run + '-' + name + width + '.png') });
  }
  await p.setViewportSize({ width: 1280, height: 900 });
  log('4 largeurs ' + name);
}
async function register(p, companyMode) {
  await goto(p, '/register');
  if (companyMode) await click(p, 'Entreprise');
  const obj = companyMode
    ? {
        nomEntreprise: 'Atelier ' + run,
        secteur: 'Logiciel',
        nomDirigeant: 'Camille',
        adresse: 'Rabat',
        siteWeb: 'https://example.test',
        email: company,
      }
    : {
        nom: 'Martin',
        prenom: 'Léa',
        filiere: 'Informatique',
        telephone: '0600000000',
        niveau: 'Licence',
        email: student,
      };
  for (const [k, v] of Object.entries({ ...obj, motDePasse: pass }))
    await p.locator('[name=' + k + ']').fill(v);
  await submit(p);
  await p.locator('.logout-button').waitFor();
  log('Inscription ' + (companyMode ? 'entreprise' : 'étudiant'));
}
async function login(p, email) {
  await goto(p, '/login');
  await p.locator('[type=email]').fill(email);
  await p.locator('[type=password]').fill(pass);
  await submit(p);
  await p.locator('.logout-button').waitFor();
  log('Connexion ' + email);
}
async function logout(p) {
  await p.locator('.logout-button').click();
  await p.waitForURL(web + '/');
  assert.equal(await p.evaluate(() => localStorage.getItem('stageflow_token')), null);
}
async function send(p, url, method = 'GET', data, status = 200) {
  const token = await p.evaluate(() => localStorage.getItem('stageflow_token'));
  const r = await p.request.fetch(api + '/api' + url, {
    method,
    data,
    headers: token ? { Authorization: 'Bearer ' + token } : {},
  });
  assert.equal(r.status(), status, url);
  if (status === 200 || status === 201) return r.json();
}
async function download(p, sel, expected) {
  const [d] = await Promise.all([p.waitForEvent('download'), p.locator(sel).first().click()]);
  assert.deepEqual(fs.readFileSync(await d.path()), expected);
  log('Octets ' + d.suggestedFilename());
}
function pdf(label) {
  let s = '%PDF-1.4\n',
    xref = '0000000000 65535 f \n';
  let objs = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>',
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ];
  const body = 'BT /F1 16 Tf 50 700 Td (' + label + ') Tj ET\n';
  objs.push('<< /Length ' + body.length + ' >>\nstream\n' + body + 'endstream');
  for (let [i, v] of objs.entries()) {
    xref += String(s.length).padStart(10, '0') + ' 00000 n \n';
    s += i + 1 + ' 0 obj\n' + v + '\nendobj\n';
  }
  return Buffer.from(
    s +
      'xref\n0 6\n' +
      xref +
      'trailer\n<< /Root 1 0 R /Size 6 >>\nstartxref\n' +
      s.length +
      '\n%%EOF\n',
  );
}
const file = (name) => ({ name: name + '.pdf', mimeType: 'application/pdf', buffer: pdf(name) });
const a = await tab(),
  e = await tab(),
  c = await tab();
const row = (p) => p.locator('tbody tr').filter({ hasText: title }).first();
const detail = async (p) => {
  current = p;
  await row(p).getByText('Voir les détails').click();
  await p.locator('.candidature-details[open]').waitFor();
};
const cv = 'CV' + run,
  version = 'Convention' + run;
async function depot(name) {
  const input = a.locator('input[name=fichier]');
  await a
    .locator('.admin-convention-section, .profile-cv-picker, .profile-cv-name, .admin-convention')
    .first()
    .waitFor();
  if (!(await input.count()))
    await a
      .getByRole('button', { name: /Remplacer/ })
      .first()
      .click();
  await input.setInputFiles(file(name));
  const replace = await a.getByText('Valider le remplacement').count();
  await a.locator('.profile-cv-picker [type=submit]').click();
  if (replace) await confirm(a);
  await a
    .locator('strong.profile-cv-name')
    .filter({ hasText: name + '.pdf' })
    .waitFor();
}
async function gestion() {
  await goto(c, '/');
  await c.setViewportSize({ width: 390, height: 844 });
  await c.locator('.landing-menu-toggle').click();
  await c.locator('.landing-nav-actions a[href="/login"]').click();
  await c.waitForURL('**/login');
  log('Menu mobile');
  await login(a, admin);
  await goto(a, '/admin');
  await a.locator('.admin-users-table').waitFor();
  await layouts(a, 'comptes');
  for (const t of ['etudiants', 'entreprises', 'tous']) {
    await a.locator('#admin-user-tab-' + t).click();
    await a.locator('tbody tr').first().waitFor();
  }
  await register(e, false);
  const peer = await e.context().newPage();
  await peer.goto(web + '/etudiant/profil');
  await peer.locator('.profile-edit-button').waitFor();
  await logout(e);
  await peer.waitForURL('**/login');
  await peer.close();
  log('Déconnexion multi-onglets');
  const receive = async (fn, meth, part) => {
    await Promise.all([
      a.waitForResponse((r) => r.request().method() === meth && r.url().includes(part)),
      fn(),
    ]);
  };
  await a.locator('[type=search]').fill(student);
  const target = a.locator('tbody tr').filter({ hasText: student }).first();
  await target.getByText('Bloquer', { exact: true }).click();
  await receive(() => confirm(a), 'PUT', '/bloquer');
  await target.getByText('Débloquer').click();
  await receive(() => confirm(a), 'PUT', '/debloquer');
  await target.getByText('Modifier').click();
  await a.locator('dialog [name=email]').fill('edit' + student);
  await layouts(a, 'identifiants');
  await receive(() => a.locator('dialog button[type=submit]').click(), 'PUT', '/utilisateurs/');
  await a.locator('[type=search]').fill('edit' + student);
  await target.getByText('Supprimer').click();
  await receive(() => confirm(a), 'DELETE', '/utilisateurs/');
  await target.waitFor({ state: 'hidden' });
  log('Blocage, déblocage, édition et suppression');
  await login(c, 'webprincipal@example.test');
  await login(e, 'leaprincipal@example.test');
  const offer = await send(
    c,
    '/offres',
    'POST',
    {
      titre: title,
      description: 'Stage de test',
      secteur: 'Logiciel',
      duree: 3,
      dateLimite: '2030-01-01',
      places: 1,
    },
    201,
  );
  await goto(e, '/etudiant/offres/' + offer.id);
  await e.locator('button.apply-button').click();
  await e.locator('#candidature-motivation').fill('Une nouvelle candidature pour un stage de test');
  await Promise.all([
    e.waitForResponse((r) => r.url().endsWith('/candidatures') && r.status() === 201),
    submit(e),
  ]);
  await goto(c, '/entreprise/candidatures');
  await row(c).locator('.refuse-button').click();
  await confirm(c);
  await row(c).locator('.refuse-button').waitFor({ state: 'detached' });
  const rr = (await send(e, '/etudiant/candidatures')).find((d) => d.offreId === offer.id);
  assert.equal(rr.statut, 'REFUSEE');
  log('Refus');
  await goto(c, '/entreprise/offres');
  await row(c).getByText('Clôturer').click();
  await confirm(c);
  await row(c).getByText('Clôturer').waitFor({ state: 'detached' });
  await send(
    c,
    '/offres',
    'POST',
    {
      titre: 'Jetable' + run,
      description: 'Test suppression',
      secteur: 'Web',
      duree: 2,
      dateLimite: '2030-01-01',
    },
    201,
  );
  await goto(c, '/entreprise/offres');
  const jet = c
    .locator('tbody tr')
    .filter({ hasText: 'Jetable' + run })
    .first();
  await jet.getByText('Supprimer').click();
  await c.keyboard.press('Escape');
  await jet.getByText('Supprimer').click();
  await confirm(c);
  await jet.waitFor({ state: 'hidden' });
  log('Clôture et suppression, annulation par Échap');
  const autre = (await send(a, '/admin/candidatures')).find(
    (x) => x.etudiantEmail === 'learelance@example.test',
  );
  assert.ok(autre);
  await send(e, '/candidatures/' + autre.id + '/convention', 'GET', undefined, 403);
  await send(e, '/candidatures/' + autre.id + '/cv', 'GET', undefined, 403);
  log('Documents tiers interdits');
  assert.deepEqual(errors, []);
  log('Aucune erreur inattendue');
}
async function reprise() {
  await login(a, admin);
  const stages = await send(a, '/admin/candidatures?statut=TERMINEE');
  for (const nom of ['principal', 'relance']) {
    const stage = stages.find((x) => x.etudiantEmail === 'lea' + nom + '@example.test');
    assert.equal(stage.evaluation.note, 18);
    assert.equal(stage.statutEnvoiConvention, 'ENVOYE');
    assert.equal(stage.nombreTentativesConvention, nom === 'principal' ? 1 : 2);
    await login(e, stage.etudiantEmail);
    await goto(e, '/etudiant/candidatures');
    await e
      .locator('tbody tr')
      .filter({ hasText: 'Développement ' + nom })
      .getByText('Voir les détails')
      .click();
    await download(e, 'dialog .convention-download button', pdf('Convention' + nom));
    await click(e, 'Fermer');
    await logout(e);
  }
  assert.equal(fs.readdirSync(work).filter((n) => n.endsWith('.eml')).length, 2);
  assert.deepEqual(errors, []);
  log('Persistance après redémarrage, aucun renvoi');
}
async function parcours() {
  await goto(e, '/');
  await layouts(e, 'accueil');
  await goto(e, '/admin');
  await e.waitForURL('**/login');
  await register(e, false);
  await logout(e);
  await register(c, true);
  await logout(c);
  await login(c, company);
  await goto(c, '/entreprise/offres');
  await c.locator('.empty-state').waitFor();
  await c.locator('.new-offer-button').click();
  const dates = ['01-05', '02-01', '05-01'].map((x) => new Date().getFullYear() + 2 + '-' + x);
  for (const [k, v] of Object.entries({
    titre: title,
    description: 'Projet web en équipe pour un stage de fin de cycle',
    secteur: 'Logiciel',
    duree: '3',
    places: '2',
    lieu: 'Rabat',
    competences: 'Java',
    dateLimite: dates[0],
    dateDebut: dates[1],
    dateFin: dates[2],
  }))
    await c.locator('[name=' + k + ']').fill(v);
  await layouts(c, 'offre');
  await submit(c);
  await row(c).getByText('Modifier').click();
  await c.locator('[name=lieu]').fill('');
  await submit(c);
  await row(c).getByText('Non précisé').waitFor();
  const offer = (await send(c, '/entreprise/offres')).find((x) => x.titre === title);
  assert.ok(!offer.lieu);
  log('Offre créée, lieu effacé');
  await login(e, student);
  await goto(e, '/admin');
  await e.waitForURL('**/etudiant/offres');
  await goto(e, '/etudiant/candidatures');
  await e.locator('.empty-state').waitFor();
  log('Accès protégé et état vide');
  await goto(e, '/etudiant/profil');
  await e.locator('.profile-edit-button').click();
  for (const [k, v] of Object.entries({
    cne: 'CNE' + run,
    cni: 'CNI' + run,
    diplomes: 'Licence',
    ville: 'Rabat',
    province: 'Rabat',
    lieuNaissance: 'Agadir',
    dateNaissance: '2001-05-12',
  }))
    await e.locator('#profil-' + k).fill(v);
  await layouts(e, 'profil');
  await e.locator('.profile-form button[type=submit]').click();
  await tx(e, 'Profil mis à jour').waitFor();
  for (const name of ['ancien', cv]) {
    if (name === cv) await click(e, 'Remplacer mon CV');
    await e.locator('input[name=cv]').setInputFiles(file(name));
    await e.locator('.profile-cv-picker [type=submit]').click();
    await tx(e, 'Remplacer mon CV').waitFor();
  }
  await download(e, 'button:has-text("Télécharger")', pdf(cv));
  await goto(e, '/etudiant/offres');
  await e.getByPlaceholder('Titre ou description').fill(title);
  await click(e, 'Rechercher');
  await e.locator('.offer-card').filter({ hasText: title }).getByRole('link').click();
  await e.locator('button.apply-button').click();
  await e.locator('#candidature-motivation').fill('Court');
  await submit(e);
  await e.locator('.field-error').first().waitFor();
  await e
    .locator('#candidature-motivation')
    .fill('Je souhaite approfondir mes compétences en développement web.');
  if (retry) {
    await e.locator('input[value=CANDIDATURE]').check();
    await e.locator('#candidature-cv').setInputFiles(file('Specifique'));
  } else await e.locator('input[value=PROFIL]').check();
  await layouts(e, 'candidature');
  await Promise.all([
    e.waitForResponse((r) => r.url().endsWith('/candidatures') && r.status() === 201),
    submit(e),
  ]);
  log(retry ? 'Motivation et CV spécifique' : 'Motivation et réutilisation CV');
  await goto(c, '/entreprise/candidatures');
  await download(c, '.download-button', pdf(retry ? 'Specifique' : cv));
  await row(c).locator('.accept-button').click();
  await confirm(c);
  await row(c).locator('.accept-button').waitFor({ state: 'detached' });
  log('Acceptation');
  await login(a, admin);
  await goto(a, '/admin/offres');
  await row(a).getByText('Masquer').click();
  await row(a).getByText('Afficher').click();
  await row(a).getByText('Masquer').waitFor();
  await goto(a, '/admin/candidatures');
  await row(a).waitFor();
  await depot(version);
  await row(a).getByText('Confirmer le stage').click();
  if (retry) {
    const panne = path.join(work, 'panne');
    fs.writeFileSync(panne, '1', { flag: 'wx' });
    try {
      await confirm(a);
      await row(a).getByText('Échec de l’envoi').waitFor({ timeout: 15000 });
    } finally {
      fs.unlinkSync(panne);
    }
    await goto(e, '/etudiant/candidatures');
    await detail(e);
    await download(e, 'dialog .convention-download button', pdf(version));
    await depot('AutrePDF');
    const b = row(a).getByText('Relancer l’envoi');
    await b.evaluate((b) => {
      b.click();
      b.click();
    });
    await a.waitForTimeout(250);
    if (await a.locator('dialog[open]').count()) await confirm(a);
    log('Échec et relance après remplacement');
  } else {
    await layouts(a, 'confirmation');
    await confirm(a);
  }
  await row(a).getByText('Accepté par le serveur SMTP', { exact: true }).waitFor({ timeout: 15000 });
  await layouts(a, 'suivi');
  assert.equal(calls.filter((x) => x.includes('/relancer 202')).length, retry ? 1 : 0);
  const captures = fs
    .readdirSync(work)
    .filter((x) => x.endsWith('.eml') && fs.readFileSync(path.join(work, x), 'utf8').includes(student));
  assert.equal(captures.length, 1);
  const capture = path.join(work, captures[0]);
  assert.ok(fs.readFileSync(capture, 'utf8').includes(company));
  assert.deepEqual(fs.readFileSync(capture.replace(/\.eml$/, '.pdf')), pdf(version));
  log('SMTP et suivi asynchrone');
  await download(a, '.convention-download button', pdf(retry ? 'AutrePDF' : version));
  await goto(e, '/etudiant/candidatures');
  await detail(e);
  await download(e, 'dialog .convention-download button', pdf(version));
  await click(e, 'Fermer');
  await goto(c, '/entreprise/candidatures');
  await detail(c);
  await download(c, 'dialog .convention-download button', pdf(version));
  await click(c, 'Fermer');
  await row(c).getByText('Terminer et évaluer').click();
  await c.locator('[name=note]').fill('21');
  await submit(c);
  await c.locator('.evaluation-modal .field-error').waitFor();
  await c.locator('[name=note]').fill('18');
  await c.locator('[name=commentaire]').fill('Excellent travail');
  await layouts(c, 'evaluation');
  await submit(c);
  await c.locator('.evaluation-modal').waitFor({ state: 'detached' });
  await goto(e, '/etudiant/candidatures');
  await detail(e);
  await tx(e, 'Excellent travail').waitFor();
  await layouts(e, 'dossier');
  const fin = (await send(a, '/admin/candidatures?statut=TERMINEE')).find((x) => x.offreId === offer.id);
  assert.equal(fin.nombreTentativesConvention, retry ? 2 : 1);
  assert.equal(fin.evaluation.note, 18);
  assert.equal(fin.placesAttribuees, 1);
  assert.equal(fin.statutEnvoiConvention, 'ENVOYE');
  await send(e, '/admin/candidatures', 'GET', undefined, 403);
  await send(c, '/admin/conventions/' + fin.id + '/relancer', 'POST', undefined, 403);
  log('Évaluation, permissions et capacité');
  assert.deepEqual(errors, []);
  log('Pas d’erreur JS, HTTP ou de débordement détecté');
}
try {
  if (run === 'gestion') await gestion();
  else if (run === 'reprise') await reprise();
  else await parcours();
} catch (err) {
  console.error(errors, calls.slice(-8), current?.url());
  throw err;
} finally {
  fs.writeFileSync(path.join(work, run + '.json'), JSON.stringify({ checks, calls, errors }, null, 2));
  await browser.close();
}
