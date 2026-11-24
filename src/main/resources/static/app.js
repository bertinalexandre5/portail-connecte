'use strict';

const CLE_JETON = 'portail_token';
const FUSEAU = 'Europe/Paris';

const AFFICHAGE = {
    FERME:              { val: 'Fermé',      statut: 'OK, les chiens sont enfermés',         pastille: 'repos' },
    OUVERT:             { val: 'Ouvert',     statut: 'Attention, les chiens peuvent sortir', pastille: 'service' },
    OUVERTURE_EN_COURS: { val: 'Ouverture…', statut: 'En mouvement',                         pastille: 'mouvement' },
    FERMETURE_EN_COURS: { val: 'Fermeture…', statut: 'En mouvement',                         pastille: 'mouvement' }
};

// L'heure est toujours affichée en heure française, quel que soit le fuseau de l'appareil ou du serveur
const formatHeure = new Intl.DateTimeFormat('fr-FR', {
    timeZone: FUSEAU, day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit'
});
const formatJour = new Intl.DateTimeFormat('fr-FR', {
    timeZone: FUSEAU, day: '2-digit', month: '2-digit', year: 'numeric'
});

const $ = (id) => document.getElementById(id);

// Profil de l'utilisateur connecté { pseudo, role, doitChangerMotDePasse }, null si personne n'est connecté
let profil = null;
// Vrai tant que le mot de passe provisoire n'a pas été remplacé : la boîte de dialogue ne peut pas être fermée
let changementObligatoire = false;

// Nombre d'événements toujours visibles dans l'historique ; les suivants (50 au plus) se déplient
const NOMBRE_RECENTS = 5;
let historiqueDeploye = false;

// ---------- Utilitaires ----------

// Les textes viennent toujours de textContent : jamais de HTML construit à partir de données reçues
function creer(balise, classes, texte) {
    const element = document.createElement(balise);
    if (classes) {
        element.className = classes;
    }
    if (texte !== undefined) {
        element.textContent = texte;
    }
    return element;
}

function afficherMessage(zone, texte, type) {
    zone.textContent = texte;
    zone.className = type ? 'erreur ' + type : 'erreur';
}

// Un hébergement gratuit endormi peut mettre une minute à répondre : on prévient l'utilisateur
async function avecMessageDeReveil(zone, operation) {
    const minuteur = setTimeout(() => {
        afficherMessage(zone, 'Le serveur se réveille, patientez quelques instants…', 'info');
    }, 4000);
    try {
        return await operation();
    } finally {
        clearTimeout(minuteur);
    }
}

function aujourdhuiAParis() {
    // La locale suédoise écrit les dates au format AAAA-MM-JJ, celui des champs <input type="date">
    return new Date().toLocaleDateString('sv-SE', { timeZone: FUSEAU });
}

// ---------- Dessin animé du portail ----------

const SVG_NS = 'http://www.w3.org/2000/svg';

// Durée d'un mouvement complet. Le simulateur met 4 secondes ; avec le vrai moteur, ce sera à ajuster.
const DUREE_MOUVEMENT_MS = 4000;
// Les battants s'ouvrent vers l'extérieur, c'est-à-dire vers le spectateur. À 90° on ne verrait plus
// qu'une tranche : on s'arrête à 70°.
const ANGLE_OUVERT = 70 * Math.PI / 180;

// Géométrie du dessin (le cadre fait 320 x 106). Les battants sont accrochés aux poteaux (les gonds) et
// mesurent 96 de large : fermés, ils se rejoignent au milieu.
const OEIL = { x: 160, y: 58 };   // point où le regard converge : le centre de la scène
const DISTANCE_OEIL = 400;        // plus elle est petite, plus la perspective est forte
const GOND_GAUCHE = 64;
const GOND_DROIT = 256;
const LARGEUR_BATTANT = 96;
const HAUT_BATTANT = 29;
const BAS_BATTANT = 90;

// Pièces d'un battant, décrites « à plat » comme sur un plan : chaque coin est un couple [u, y] où u est la
// distance au gond et y la hauteur dans le dessin. Un trait est une « polyline », un contour un « polygon ».
function piecesDuBattant() {
    const contour = [[0, HAUT_BATTANT], [LARGEUR_BATTANT, HAUT_BATTANT], [LARGEUR_BATTANT, BAS_BATTANT], [0, BAS_BATTANT]];
    const pieces = [{ forme: 'polygon', classe: 'cadre', coins: contour }];

    // Six lames : cinq traits horizontaux les séparent
    const nombreDeLames = 6;
    const hauteurLame = (BAS_BATTANT - HAUT_BATTANT) / nombreDeLames;
    for (let i = 1; i < nombreDeLames; i++) {
        const y = HAUT_BATTANT + i * hauteurLame;
        pieces.push({ forme: 'polyline', classe: 'lame', coins: [[0, y], [LARGEUR_BATTANT, y]] });
    }
    return pieces;
}

// Le battant de gauche et celui de droite sont symétriques ; la poignée est sur celui de droite, côté milieu
const MILIEU_BATTANT = (HAUT_BATTANT + BAS_BATTANT) / 2;
const BATTANTS = [
    { gond: GOND_GAUCHE, sens: 1, groupe: 'battant-gauche', pieces: piecesDuBattant() },
    {
        gond: GOND_DROIT, sens: -1, groupe: 'battant-droit',
        pieces: [
            ...piecesDuBattant(),
            {
                forme: 'polyline', classe: 'poignee',
                coins: [[LARGEUR_BATTANT - 8, MILIEU_BATTANT - 5], [LARGEUR_BATTANT - 8, MILIEU_BATTANT + 5]]
            }
        ]
    }
];

let angleActuel = 0;     // 0 = fermé, ANGLE_OUVERT = ouvert
let imageEnCours = null; // identifiant de l'animation en cours, pour pouvoir l'interrompre

// Perspective : un point plus loin du spectateur (profondeur positive) est rapproché du centre de la scène,
// un point plus proche (profondeur négative) en est éloigné et paraît plus grand
function projeter(x, y, profondeur) {
    const echelle = DISTANCE_OEIL / (DISTANCE_OEIL + profondeur);
    return [OEIL.x + (x - OEIL.x) * echelle, OEIL.y + (y - OEIL.y) * echelle];
}

function creerPiecesDuDessin() {
    for (const battant of BATTANTS) {
        const groupe = $(battant.groupe);
        for (const piece of battant.pieces) {
            piece.element = document.createElementNS(SVG_NS, piece.forme);
            piece.element.setAttribute('class', piece.classe);
            groupe.append(piece.element);
        }
    }
}

// Calcule la position à l'écran des coins de chaque pièce pour l'angle actuel
function dessinerPortail() {
    const cos = Math.cos(angleActuel);
    const sin = Math.sin(angleActuel);

    for (const battant of BATTANTS) {
        for (const piece of battant.pieces) {
            const points = piece.coins.map(([u, y]) => {
                // En s'ouvrant, un point à la distance u du gond se rapproche du poteau (u * cos)
                // et vient vers le spectateur (u * sin, en profondeur négative)
                const [xEcran, yEcran] = projeter(battant.gond + battant.sens * u * cos, y, -u * sin);
                return xEcran.toFixed(1) + ',' + yEcran.toFixed(1);
            });
            piece.element.setAttribute('points', points.join(' '));
        }
    }
}

// Fait passer le portail à l'angle voulu en dureeMs, avec un départ et une arrivée en douceur
function deplacerPortail(angleCible, dureeMs) {
    cancelAnimationFrame(imageEnCours);
    const reduireLesMouvements = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    if (dureeMs <= 0 || reduireLesMouvements) {
        angleActuel = angleCible;
        dessinerPortail();
        return;
    }

    const angleDepart = angleActuel;
    const debut = performance.now();
    const etape = (maintenant) => {
        const avancement = Math.min(1, (maintenant - debut) / dureeMs);
        const adouci = (1 - Math.cos(Math.PI * avancement)) / 2;
        angleActuel = angleDepart + (angleCible - angleDepart) * adouci;
        dessinerPortail();
        if (avancement < 1) {
            imageEnCours = requestAnimationFrame(etape);
        }
    };
    imageEnCours = requestAnimationFrame(etape);
}

// Met le dessin en accord avec l'état du portail. Un mouvement dure d'autant moins qu'il reste peu de chemin
// à faire : un portail déjà à moitié ouvert ne repart pas de zéro.
function animerPortail(codeEtat) {
    const reste = (cible) => Math.abs(cible - angleActuel) / ANGLE_OUVERT;

    switch (codeEtat) {
        case 'OUVERTURE_EN_COURS':
            deplacerPortail(ANGLE_OUVERT, DUREE_MOUVEMENT_MS * reste(ANGLE_OUVERT));
            break;
        case 'FERMETURE_EN_COURS':
            deplacerPortail(0, DUREE_MOUVEMENT_MS * reste(0));
            break;
        case 'OUVERT':
            // Si la réponse arrive avant la fin de l'animation, on termine vite plutôt que de couper net
            deplacerPortail(ANGLE_OUVERT, Math.min(700, DUREE_MOUVEMENT_MS * reste(ANGLE_OUVERT)));
            break;
        case 'FERME':
            deplacerPortail(0, Math.min(700, DUREE_MOUVEMENT_MS * reste(0)));
            break;
        default:
            // État inconnu ou déconnexion : portail fermé, sans animation
            deplacerPortail(0, 0);
    }
}

// ---------- Appels au serveur ----------

class SessionExpiree extends Error {
}

function jetonStocke() {
    return localStorage.getItem(CLE_JETON);
}

async function appeler(url, options = {}) {
    const entetes = { ...options.headers };
    const jeton = jetonStocke();
    if (jeton) {
        entetes['Authorization'] = 'Bearer ' + jeton;
    }
    return fetch(url, { ...options, headers: entetes });
}

// Un refus (401 ou 403) peut venir d'un rôle insuffisant ou d'un jeton qui n'est plus valable.
// On le vérifie : dans le second cas, on revient à l'écran de connexion.
async function appelerProtege(url, options) {
    const reponse = await appeler(url, options);
    if ((reponse.status === 401 || reponse.status === 403) && !(await sessionValide())) {
        deconnecter('Votre session a expiré, reconnectez-vous.');
        throw new SessionExpiree();
    }
    return reponse;
}

async function sessionValide() {
    try {
        return (await appeler('/compte/moi')).ok;
    } catch (erreur) {
        // Réseau coupé : on ne déconnecte pas l'utilisateur pour autant
        return true;
    }
}

// Exécute une opération en affichant dans la zone indiquée une panne de réseau éventuelle
async function executer(zone, operation) {
    try {
        await operation();
    } catch (erreur) {
        if (erreur instanceof SessionExpiree) {
            return;
        }
        afficherMessage(zone, 'Serveur injoignable, réessayez plus tard.');
    }
}

// ---------- Écrans ----------

function afficherEcranConnexion(message) {
    $('ecran-portail').classList.add('cache');
    $('ecran-login').classList.remove('cache');
    afficherMessage($('erreur-login'), message || '');
}

function afficherEcranPortail() {
    $('ecran-login').classList.add('cache');
    $('ecran-portail').classList.remove('cache');
}

// Adapte le menu et les boutons au profil : les entrées d'administration ne sont montrées qu'aux administrateurs
function appliquerProfil() {
    const connecte = profil !== null;
    $('btn-menu').classList.toggle('cache', !connecte);
    if (!connecte) {
        $('menu').classList.add('cache');
        return;
    }

    const administrateur = profil.role === 'ADMIN';
    const enAttente = profil.doitChangerMotDePasse;

    const identite = $('menu-profil');
    identite.replaceChildren(creer('strong', '', profil.pseudo),
        document.createTextNode(administrateur ? 'Administrateur' : 'Utilisateur'));

    document.querySelectorAll('#menu [data-action]').forEach((bouton) => {
        const action = bouton.dataset.action;
        const reserveAdmin = bouton.classList.contains('reserve-admin');
        // Tant que le mot de passe provisoire n'est pas remplacé, seule la déconnexion reste possible
        const visible = action === 'deconnexion' || (!enAttente && (!reserveAdmin || administrateur));
        bouton.classList.toggle('cache', !visible);
    });

    $('btn-ouvrir').disabled = enAttente;
    $('btn-fermer').disabled = enAttente;
    $('bloc-histo').classList.toggle('cache', !administrateur || enAttente);
}

function deconnecter(message) {
    localStorage.removeItem(CLE_JETON);
    profil = null;
    changementObligatoire = false;
    document.querySelectorAll('dialog[open]').forEach((dialogue) => dialogue.close());
    appliquerProfil();
    historiqueDeploye = false;
    afficherHistorique([]);
    afficherEtat('');
    afficherEcranConnexion(message);
}

// ---------- Connexion ----------

async function seConnecter(evenement) {
    evenement.preventDefault();
    const zone = $('erreur-login');
    afficherMessage(zone, '');
    const bouton = $('btn-connexion');
    bouton.disabled = true;

    let reponse;
    try {
        reponse = await avecMessageDeReveil(zone, () => fetch('/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ email: $('email').value, motDePasse: $('motDePasse').value })
        }));
    } catch (erreur) {
        afficherMessage(zone, 'Serveur injoignable, réessayez plus tard.');
        return;
    } finally {
        bouton.disabled = false;
    }
    afficherMessage(zone, '');

    if (reponse.status === 429) {
        // Trop d'échecs : le serveur explique le blocage
        afficherMessage(zone, await reponse.text());
        return;
    }
    if (!reponse.ok) {
        afficherMessage(zone, 'Identifiants invalides.');
        return;
    }

    localStorage.setItem(CLE_JETON, await reponse.text());
    $('motDePasse').value = '';
    await demarrerSession($('erreur-login'));
}

// Récupère le profil (qui valide aussi le jeton) puis affiche l'écran qui convient
async function demarrerSession(zone) {
    let reponse;
    try {
        reponse = await avecMessageDeReveil(zone, () => appeler('/compte/moi'));
    } catch (erreur) {
        afficherMessage(zone, 'Serveur injoignable, réessayez plus tard.');
        return;
    }

    if (!reponse.ok) {
        deconnecter('Votre session a expiré, reconnectez-vous.');
        return;
    }

    profil = await reponse.json();
    afficherMessage(zone, '');
    afficherEcranPortail();
    appliquerProfil();

    if (profil.doitChangerMotDePasse) {
        ouvrirChangementMotDePasse(true);
        return;
    }
    await chargerPortail();
}

// ---------- Portail ----------

function afficherEtat(codeEtat) {
    const infos = AFFICHAGE[codeEtat] || { val: codeEtat || '…', statut: '—', pastille: 'repos' };
    $('etat').textContent = infos.val;
    $('statut').textContent = infos.statut;
    $('pastille').className = 'pill ' + infos.pastille;
    // Le dessin est une image : on décrit l'état par écrit pour les lecteurs d'écran
    $('dessin-portail').setAttribute('aria-label', 'Portail : ' + infos.val);
    animerPortail(codeEtat);
}

async function chargerPortail() {
    const zone = $('message-portail');
    await executer(zone, async () => {
        await chargerEtat();
        if (profil.role === 'ADMIN') {
            await chargerHistorique();
        }
    });
}

async function chargerEtat() {
    const reponse = await appelerProtege('/portail/etat');
    if (reponse.ok) {
        afficherEtat(await reponse.json());
    }
}

async function chargerHistorique() {
    const reponse = await appelerProtege('/portail/historique');
    if (!reponse.ok) {
        return;
    }

    // Le serveur renvoie déjà les événements du plus récent au plus ancien
    afficherHistorique(await reponse.json());
}

function creerLigneHistorique(evenement) {
    const action = creer('span', 'act', evenement.typeAction === 'OUVERTURE' ? 'Ouverture' : 'Fermeture');
    if (evenement.auteur) {
        action.append(document.createTextNode(' par '), creer('span', 'qui', evenement.auteur));
    }

    const ligne = creer('div', 'ev');
    ligne.append(
        creer('span', 'tag ' + evenement.typeAction),
        action,
        creer('span', 'tm', formatHeure.format(new Date(evenement.dateHeure)))
    );
    return ligne;
}

// Les 5 derniers événements sont toujours visibles ; les plus anciens se déplient avec la flèche
function afficherHistorique(evenements) {
    const recents = $('historique');
    const anciens = $('historique-ancien');
    recents.replaceChildren();
    anciens.replaceChildren();

    if (evenements.length === 0) {
        recents.append(creer('div', 'vide', 'Aucune activité pour le moment.'));
    }
    evenements.slice(0, NOMBRE_RECENTS).forEach((evenement) => recents.append(creerLigneHistorique(evenement)));
    evenements.slice(NOMBRE_RECENTS).forEach((evenement) => anciens.append(creerLigneHistorique(evenement)));

    const nombreAnciens = evenements.length - NOMBRE_RECENTS;
    $('btn-histo-plus').classList.toggle('cache', nombreAnciens <= 0);
    $('libelle-histo-plus').textContent = nombreAnciens === 1
        ? '1 action plus ancienne'
        : nombreAnciens + ' actions plus anciennes';
    appliquerDeploiementHistorique();
}

function appliquerDeploiementHistorique() {
    $('historique-ancien').classList.toggle('cache', !historiqueDeploye);
    $('btn-histo-plus').setAttribute('aria-expanded', String(historiqueDeploye));
}

function basculerHistorique() {
    historiqueDeploye = !historiqueDeploye;
    appliquerDeploiementHistorique();
}

async function envoyerAction(action) {
    const boutons = [$('btn-ouvrir'), $('btn-fermer')];
    const zone = $('message-portail');
    afficherMessage(zone, '');
    boutons.forEach((bouton) => { bouton.disabled = true; });
    afficherEtat(action === 'ouvrir' ? 'OUVERTURE_EN_COURS' : 'FERMETURE_EN_COURS');

    await executer(zone, async () => {
        const reponse = await appelerProtege('/portail/' + action, { method: 'POST' });
        if (!reponse.ok) {
            afficherMessage(zone, 'Action refusée.');
        }
        await chargerEtat();
        if (profil.role === 'ADMIN') {
            await chargerHistorique();
        }
    });

    // Si la session a expiré entre-temps, il n'y a plus rien à réactiver
    if (profil !== null) {
        boutons.forEach((bouton) => { bouton.disabled = false; });
    }
}

// ---------- Menu burger ----------

function basculerMenu(ouvrir) {
    const menu = $('menu');
    const doitOuvrir = ouvrir === undefined ? menu.classList.contains('cache') : ouvrir;
    menu.classList.toggle('cache', !doitOuvrir);
    $('btn-menu').setAttribute('aria-expanded', String(doitOuvrir));
}

const ACTIONS_MENU = {
    'mot-de-passe': () => ouvrirChangementMotDePasse(false),
    'creer-compte': () => ouvrirCreationCompte(),
    'gerer-comptes': () => ouvrirGestionComptes(),
    'deconnexion': () => deconnecter('')
};

// ---------- Changement de mot de passe ----------

function ouvrirChangementMotDePasse(obligatoire) {
    changementObligatoire = obligatoire;
    $('form-mdp').reset();
    afficherMessage($('message-mdp'), '');
    $('intro-mdp-force').classList.toggle('cache', !obligatoire);
    $('btn-annuler-mdp').classList.toggle('cache', obligatoire);
    $('dlg-mdp').showModal();
    $('mdp-actuel').focus();
}

async function changerMotDePasse(evenement) {
    evenement.preventDefault();
    const zone = $('message-mdp');
    const [actuel, nouveau, confirmation] = ['mdp-actuel', 'mdp-nouveau', 'mdp-confirmation']
        .map((id) => $(id).value);

    // Une faute de frappe se détecte dans le navigateur, sans solliciter le serveur
    if (nouveau !== confirmation) {
        afficherMessage(zone, 'La confirmation ne correspond pas.');
        return;
    }

    await executer(zone, async () => {
        const reponse = await appelerProtege('/compte/mot-de-passe', {
            method: 'PUT',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ ancienMotDePasse: actuel, nouveauMotDePasse: nouveau })
        });

        if (!reponse.ok) {
            // Le serveur explique le refus (mot de passe actuel faux, nouveau trop court...)
            afficherMessage(zone, (await reponse.text()) || 'Modification impossible.');
            return;
        }

        // Les anciens jetons sont invalidés (celui de cet appareil aussi) : le serveur en renvoie un neuf
        localStorage.setItem(CLE_JETON, await reponse.text());
        $('form-mdp').reset();

        if (changementObligatoire) {
            changementObligatoire = false;
            $('dlg-mdp').close();
            profil.doitChangerMotDePasse = false;
            appliquerProfil();
            await chargerPortail();
        } else {
            afficherMessage(zone, 'Mot de passe modifié.', 'succes');
        }
    });
}

// ---------- Mot de passe provisoire (création de compte, réinitialisation) ----------

function afficherSecret(titre, motDePasse) {
    $('titre-secret').textContent = titre;
    $('secret-valeur').textContent = motDePasse;
    afficherMessage($('message-secret'), '');
    $('dlg-secret').showModal();
}

async function copierSecret() {
    const zone = $('message-secret');
    try {
        await navigator.clipboard.writeText($('secret-valeur').textContent);
        afficherMessage(zone, 'Copié dans le presse-papiers.', 'succes');
    } catch (erreur) {
        afficherMessage(zone, 'Copie impossible : sélectionnez le mot de passe et copiez-le à la main.');
    }
}

// ---------- Création d'un compte ----------

function ouvrirCreationCompte() {
    $('form-creation').reset();
    afficherMessage($('message-creation'), '');
    $('date-fin').min = aujourdhuiAParis();
    $('dlg-creation').showModal();
    $('pseudo-nouveau').focus();
}

async function creerCompte(evenement) {
    evenement.preventDefault();
    const zone = $('message-creation');

    await executer(zone, async () => {
        const reponse = await appelerProtege('/admin/utilisateurs', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                pseudo: $('pseudo-nouveau').value,
                email: $('email-nouveau').value,
                valableJusquAu: $('date-fin').value || null
            })
        });

        if (!reponse.ok) {
            afficherMessage(zone, (await reponse.text()) || 'Création impossible.');
            return;
        }

        const cree = await reponse.json();
        $('dlg-creation').close();
        afficherSecret('Compte créé pour ' + cree.compte.pseudo, cree.motDePasseProvisoire);
    });
}

// ---------- Gestion des comptes ----------

async function ouvrirGestionComptes() {
    $('dlg-comptes').showModal();
    await rafraichirComptes();
}

async function rafraichirComptes() {
    const zone = $('message-comptes');
    afficherMessage(zone, '');

    await executer(zone, async () => {
        const reponse = await appelerProtege('/admin/utilisateurs');
        if (!reponse.ok) {
            afficherMessage(zone, 'Impossible de charger les comptes.');
            return;
        }
        afficherComptes(await reponse.json());
    });
}

// Bouton qui demande une seconde pression pour confirmer une action qu'on ne peut pas défaire
function boutonAvecConfirmation(libelle, classes, action) {
    const bouton = creer('button', 'mini ' + classes, libelle);
    bouton.type = 'button';
    let minuteur = null;

    bouton.addEventListener('click', () => {
        if (minuteur === null) {
            bouton.textContent = 'Confirmer ?';
            minuteur = setTimeout(() => {
                bouton.textContent = libelle;
                minuteur = null;
            }, 4000);
            return;
        }
        clearTimeout(minuteur);
        minuteur = null;
        bouton.textContent = libelle;
        action();
    });
    return bouton;
}

function afficherComptes(comptes) {
    const liste = $('liste-comptes');
    liste.replaceChildren();

    for (const compte of comptes) {
        const nom = creer('div', 'nom', compte.pseudo);
        if (compte.role === 'ADMIN') {
            nom.append(creer('span', 'badge', 'Admin'));
        }
        if (!compte.actif) {
            nom.append(creer('span', 'badge alerte', 'Désactivé'));
        }
        if (compte.expire) {
            nom.append(creer('span', 'badge alerte', 'Expiré'));
        }

        let detail = compte.email;
        if (compte.expireLe) {
            // L'expiration tombe au début du lendemain : le dernier jour valable est la veille
            detail += ' · valable jusqu\'au ' + formatJour.format(new Date(new Date(compte.expireLe).getTime() - 1));
        }

        const ligne = creer('div', 'ligne-compte');
        ligne.append(nom, creer('div', 'detail', detail));

        // L'administrateur ne gère pas son propre compte ici : « Changer mon mot de passe » est dans le menu
        if (compte.role !== 'ADMIN') {
            const actions = creer('div', 'actions-compte');

            const basculer = creer('button', 'mini', compte.actif ? 'Désactiver' : 'Réactiver');
            basculer.type = 'button';
            basculer.addEventListener('click', () => changerActivation(compte));

            actions.append(
                basculer,
                boutonAvecConfirmation('Nouveau mot de passe', '', () => reinitialiserMotDePasse(compte)),
                boutonAvecConfirmation('Supprimer', 'danger', () => supprimerCompte(compte))
            );
            ligne.append(actions);
        }
        liste.append(ligne);
    }
}

async function changerActivation(compte) {
    await actionSurCompte('/admin/utilisateurs/' + compte.id + '/activation', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: String(!compte.actif)
    });
}

async function supprimerCompte(compte) {
    await actionSurCompte('/admin/utilisateurs/' + compte.id, { method: 'DELETE' });
}

async function reinitialiserMotDePasse(compte) {
    await actionSurCompte('/admin/utilisateurs/' + compte.id + '/mot-de-passe', { method: 'POST' },
        (resultat) => afficherSecret('Nouveau mot de passe pour ' + compte.pseudo, resultat.motDePasseProvisoire));
}

async function actionSurCompte(url, options, apresSucces) {
    const zone = $('message-comptes');
    afficherMessage(zone, '');

    await executer(zone, async () => {
        const reponse = await appelerProtege(url, options);
        if (!reponse.ok) {
            afficherMessage(zone, (await reponse.text()) || 'Action impossible.');
            return;
        }
        if (apresSucces) {
            apresSucces(await reponse.json());
        }
        await rafraichirComptes();
    });
}

// ---------- Branchements ----------

$('ecran-login').addEventListener('submit', seConnecter);
$('btn-ouvrir').addEventListener('click', () => envoyerAction('ouvrir'));
$('btn-fermer').addEventListener('click', () => envoyerAction('fermer'));

$('btn-histo-plus').addEventListener('click', basculerHistorique);
$('btn-menu').addEventListener('click', () => basculerMenu());
$('menu').addEventListener('click', (evenement) => {
    const bouton = evenement.target.closest('[data-action]');
    if (bouton) {
        basculerMenu(false);
        ACTIONS_MENU[bouton.dataset.action]();
    }
});
// Un clic ailleurs ou la touche Échap referme le menu
document.addEventListener('click', (evenement) => {
    if (!evenement.target.closest('#menu, #btn-menu')) {
        basculerMenu(false);
    }
});
document.addEventListener('keydown', (evenement) => {
    if (evenement.key === 'Escape') {
        basculerMenu(false);
    }
});

// Tout élément marqué data-fermer ferme sa boîte de dialogue
document.addEventListener('click', (evenement) => {
    const bouton = evenement.target.closest('[data-fermer]');
    if (bouton) {
        bouton.closest('dialog').close();
    }
});

$('form-mdp').addEventListener('submit', changerMotDePasse);
$('dlg-mdp').addEventListener('cancel', (evenement) => {
    // La touche Échap ne doit pas permettre d'éviter le changement obligatoire
    if (changementObligatoire) {
        evenement.preventDefault();
    }
});
// Chrome laisse fermer une boîte de dialogue avec Échap malgré le cancel ci-dessus si on insiste : on la rouvre
$('dlg-mdp').addEventListener('close', () => {
    if (changementObligatoire && profil !== null) {
        $('dlg-mdp').showModal();
    }
});
$('form-creation').addEventListener('submit', creerCompte);
$('btn-copier').addEventListener('click', copierSecret);

creerPiecesDuDessin();
dessinerPortail();

// Au chargement : si un jeton est déjà stocké, on va directement au portail.
if (jetonStocke()) {
    afficherEcranPortail();
    demarrerSession($('message-portail'));
}
