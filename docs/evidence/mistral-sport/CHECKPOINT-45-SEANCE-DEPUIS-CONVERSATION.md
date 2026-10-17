# CHECKPOINT 45 — DEMANDE DE SÉANCE DEPUIS UNE CONVERSATION

Réponse au constat Galaxy : Gemma répond, mais « Je veux une séance Full Body de
45 minutes » → « J'ai tout le matériel » → « Oui » n'aboutissait qu'à des
considérations générales et des re-confirmations, sans jamais construire la séance.

## Mission et périmètre

Permettre à une intention conversationnelle suffisamment claire d'aboutir à une
proposition sportive concrète **calculée par le moteur** (Sport Lab 44), pas improvisée
par le modèle. Périmètre : module conversationnel typé dans `engine-core` + tests ;
le raccord Android minimal est spécifié pour Cursor, rien n'est publié sur sa branche.

## Livré : `SessionOnDemandConversation`

Un module PUR (aucune écriture, aucun journal, aucune persistance) qui fait trois choses :

1. **Fusion typée des tours** — `OnDemandConversationState` (immutable) garde tout ce
   qui a été dit : discipline, durée, matériel (« j'ai tout » / « sans matériel »),
   exclusions. « Oui, j'ai tout » répond au MATÉRIEL déjà demandé, il ne relance jamais
   une série équivalente de questions. Une information déjà donnée n'est jamais
   redemandée. Les allers-retours via `pendingQuestion` conservent chaque acquis.
2. **Déclenchement** — dès que discipline + durée sont connues (la durée peut venir du
   budget indicatif des réglages), `SessionOnDemand.propose` calcule la séance. Pas de
   question quand rien ne manque : une demande déjà précise (« Full Body 45 minutes »)
   produit la séance AU PREMIER TOUR.
3. **Rendu intégral** — `OnDemandConversationTurn.Offered.facts` dit TOUT ce que le
   moteur a prescrit : échauffement, exercices, séries × répétitions (par côté le cas
   échéant), durées, repos, tempo, RIR, **allures en min/km pour chaque portion
   courue**, **charges avec convention ET provenance** (« poids du corps — aucune
   charge additionnelle présumée » / « machine X kg — reprise de votre dernière
   exposition réalisée comparable, aucune extrapolation »), tronc, mobilité, retour au
   calme, durée estimée — plus les notices du moteur. Si 45 min sont demandées et qu'un
   volume inférieur est prudent, la durée inférieure est proposée avec **les deux
   nombres et l'explication** (« moins que ta demande de 45 min, parce que c'est la
   dose prudente justifiée par tes données réelles ») — jamais de remplissage.

Trois issues closes : `Ask` (une seule question ciblée, avec la raison), `Offered`
(séance complète), `Refused` (bloqueurs nommés).

## Lois conservées

- Le modèle conversationnel **explique** le rendu, il ne recalcule pas, n'invente
  aucune prescription et n'enregistre rien sans validation explicite — le résumé le
  rappelle systématiquement (« Rien n'est enregistré sans ton accord »).
- Transition vers un plan prescrit : UNIQUEMENT par l'acceptation de l'hôte
  (`SessionOnDemandBridge.accept` côté produit) ; `SessionOnDemand.accept` produit un
  départ de séance au réalisé vide, la proposition d'origine reste PROPOSED.
- Limites de volume « démontré » et restrictions individuelles du Lab 44 appliquées
  à l'identique — le module conversationnel ne fait qu'assembler la requête.
- Exclusions explicites (« pas de course aujourd'hui ») conservées sur toute la
  conversation, même si le mot « course » apparaît.

## Tests — continuité et transition (13, écrits NON exécutés)

- La recette Galaxy réelle en trois tours : séance produite dès le tour 1, « j'ai tout
  le matériel » complète sans redemander, « Oui » est idempotent (même séance).
- Une seule question à la fois (discipline OU durée), jamais une série ; durée tirée
  des réglages quand présente, demandée sinon ; acquis jamais redemandés.
- Exclusion « pas de course » durable, aucune portion `run` dans la séance.
- Rendu complet vérifié (blocs, doses, repos, RIR, poids du corps, allures /km).
- Durée prudente inférieure : les deux nombres dits dans le résumé et les faits.
- Journal intact à chaque tour ; transition par acceptation hôte uniquement ;
  refus non destructif ; bloqueurs nommés.

**Aucun test exécuté dans cette session** (environnement sans JDK). Scénarios vérifiés
statiquement contre le comportement documenté du Lab 44 (politique de volume,
budgets, exclusions) — le rejeu tranche.

## Raccord Android indispensable pour Cursor (le seul)

Côté produit, deux appels suffisent — aucun changement du `SessionOnDemandBridge`
existant :

```kotlin
// 1. Chaque tour utilisateur, avec l'état de la conversation en mémoire :
val (newState, render) = SessionOnDemandConversation.turn(
    pack, bridgeInput, now, conversationState, userText,
    settingsBudget = settings.coachMaxMinutes,
)
when (render) {
    is OnDemandConversationTurn.Ask ->     // afficher render.question.label — UNE question
    is OnDemandConversationTurn.Offered -> // faits pour Gemma : render.facts ; résumé : render.summary
                                            // acceptation via SessionOnDemandBridge (inchangé)
    is OnDemandConversationTurn.Refused -> // afficher render.blockers tels quels
}
conversationState = newState // immuable — le conserver tel quel pour le tour suivant
// 2. Rien d'autre : aucune écriture, aucun bouton supplémentaire, aucun changement du bridge.
```

Les `facts` sont prêts pour le prompt « MOTEUR » de Gemma : expliquer sans refaire.
Le `summary` est le repli déterministe. `SessionOnDemandBridge` (consultation,
acceptation, refus, absence d'écriture) reste le contrat d'enregistrement — aucune
signature ne change.

## Dépendances et limites

- Dépend du moteur Lab 44 (`SessionOnDemand.propose`) — aucune protection commune
  modifiée, aucun catalogue touché, `AssistantTurnPlanner`/`AssistantSignals` intouchés
  (le module vit à côté, sans bouger le planner existant — son intégration dans la
  boucle Assistant relève de l'arbitrage Experience/Work).
- Limite assumée : la reconnaissance est lexicale française (mots-clés sport/durée/
  matériel) ; le catalogue de mots est interne et extensible sans contrat.
- Décision UX pour Claude : affichage de la question en attente et du résumé « rien
  n'est enregistré » ; emplacement des bloqueurs.

## SHA

- SHA du lot : HEAD de `mistral/sport-2027` publiant ce checkpoint (SHA complet
  annoncé dans la PR #4, section Checkpoint 45).
