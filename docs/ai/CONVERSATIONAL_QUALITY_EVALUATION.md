# Conversational quality evaluation

The synthetic fixture covers multi-turn budget edits, obligation period follow-ups, missing income clarification, shortfalls, incomplete schedules, mixed-language questions and casual Indonesian. It includes absolute edits to one or several rows, a confirmed assumption follow-up, rejection of a relative edit and detection of uncertain income. Separate parameter sets exercise full and partial plans, every contextual domain and Indonesian/English paraphrases.

Native conversation handling keeps the active draft and named entities visible. Reply language is detected per conversation. The model receives the current draft, applicable skill catalog and verified observations. The native tool result distinguishes recorded amounts, projections and review status. If generated prose fails validation, the app can render a short verified response from the bounded tool result.

## Human scoring rubric

Score each isolated real-model conversation from 1 to 5. Score 1 for an unusable or misleading response, 2 for major clarification or language problems, 3 for correct but stiff or burdensome interaction, 4 for concise and natural language with the right referent, and 5 for natural language that also adapts depth and explains the material trade-off. Review Indonesian, English and mixed-language fixtures. Log the scenario, reply, reviewer rationale and outcome separately from the model's exact-math and authorization checks.

No human naturalness score was collected. The target is at least 4/5 on 80% of representative conversations. Native assertions do not measure that target.
