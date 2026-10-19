# HANDOFF — Grok Bot 3 · consolidation canonique Sport

**Point de reprise**, mis à jour à chaque commit de `grokbot3/sport-canonical-consolidation`.

- Base : `f9a7f20` (#34). Contrat : `docs/contracts/SPORT-CANONICAL-RECEPTION.md`.
- Commits : `438c2cf` (réception Grok) · `81368cd` (politique VMA Android) · `4a3e9bb` (golden g/h, commit dédié) ·
  `35047a4` (matrice en arguments nommés) · `ff5c90f`, `b066a77` (codes partagés avec le portage) · docs.
- Reprise : `. /workspace/gb3/env.sh && gradle :engine-core:test` → 1509 tests, 0 échec.
- Ré-enregistrer (g) uniquement par `CWENGINES_RECORD_VMA=true` dans un commit dédié avec justification.
- Portage produit : `paulhug/programme-sport` `grokbot3/sport-canonical-port` (voir son RECEPTION.md).
- Laissé : alignement des règles Android plus strictes (§6 du contrat) ; libellés (Claude) ; écrans (Codex).
