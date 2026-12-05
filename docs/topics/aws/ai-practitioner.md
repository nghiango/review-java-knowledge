# AWS AI Practitioner (AIF-C01)

Start by identifying the type of problem, then explain the model and AWS service choices, expected failure modes, and controls. Use the official exam guide for the current scope and service list. [AWS exam guide](https://docs.aws.amazon.com/aws-certification/latest/ai-practitioner-01/ai-practitioner-01.html)

| Scored domain | Weight | Practice |
|---|---:|---|
| AI and ML fundamentals | 20% | Match learning approaches and metrics to business problems. |
| Generative AI fundamentals | 24% | Explain tokens, embeddings, capabilities, limitations, and AWS tooling. |
| Foundation model applications | 28% | Choose prompting, retrieval, fine-tuning, model selection, and evaluation approaches. |
| Responsible AI | 14% | Explain fairness, explainability, and human oversight. |
| Security, compliance, and governance | 14% | Protect data and identity, and document how models and systems are used. |

## Match the technique to the task

| Task | Starting technique | How to tell if it works |
|---|---|---|
| Predict whether an email is spam | Supervised classification with labeled examples | Precision shows how often flagged mail is truly spam. Recall shows how much spam you catch. |
| Forecast order volume | Forecasting or regression, with a time-ordered split | Compare error against a simple baseline and check performance during peak periods. |
| Group customers by behavior | Unsupervised clustering | Check cluster stability and usefulness for the intended decision. |
| Train actions from feedback | Reinforcement learning when there is an environment and meaningful reward | Check reward behavior, unintended incentives, and safety before real deployment. |
| Draft or summarize a support reply | Generative model with task instructions and approved context | Measure faithfulness, completeness, safety, and human correction rate. |

For supervised models, keep evaluation data separate from training data. Fit preprocessing
on training data and guard against leakage. Deploy via batch inference when results can
wait or online inference when the application needs an immediate response. Monitor data
drift, performance, and feedback after release. SageMaker AI supports building, training,
and deploying models. Consider purpose-built services such as Textract for document
extraction, Transcribe for speech-to-text, and Rekognition for supported image analysis.

## How foundation model applications work

A **token** is a model input or output unit. An **embedding** is a numeric representation that
can support similarity search. The **context window** bounds what the model can process in
one call. A multimodal model accepts or produces more than one modality, depending on the
model. Generative models can produce plausible incorrect answers. Increasing context or
changing sampling does not establish factual accuracy.

| Approach | Use it when | Evaluate |
|---|---|---|
| Prompt instructions, zero-shot or few-shot | The model already has enough capability and needs task guidance or an output format. | Compare prompts on a held-out set. Test format compliance and edge cases. |
| Retrieval-augmented generation (RAG) | Answers need current, private, or cited source material. | Measure retrieval relevance and answer grounding separately. |
| Fine-tuning | The desired behavior is consistent and supported by enough high-quality examples. | Compare with prompting and RAG baselines. Recheck safety and generalization. |
| Pretraining | You need to create a foundation model and can support its data and compute requirements. | Validate training data, cost, and performance across tasks. |
| Agent or tool calling | The application must query a system or perform a bounded action. | Check tool choice, arguments, permissions, and behavior on failure. |

Amazon Bedrock provides managed access to foundation models and features such as Knowledge
Bases for retrieval and Guardrails for supported safety controls. SageMaker AI is relevant
when you need a managed ML workflow with more control over training or deployment. Compare
input modalities, model quality, latency, throughput, context sizes, and total cost on
your workload. Model availability and features vary.

## Responsible use and security

- Check quality and fairness across representative user groups. Explain when the answer
  needs human review and expose source citations when they help users verify it.
- Track dataset provenance, model and prompt versions, evaluation results, and release
  decisions. Use tools such as SageMaker Clarify or model cards where they fit the workflow.
- Restrict data and role permissions, encrypt where appropriate, and decide what can be
  logged or retained. Treat prompts and retrieved text as untrusted input. Validate
  outputs and keep sensitive information out of unrestricted logs.

## Worked case — Support assistant

Compare three jobs before choosing a model. Ticket routing is classification, pulling an
invoice total from a scanned form is extraction, and drafting an answer from a policy is
generation. For the last job, retrieve current approved policy documents, generate a
cited draft, and ask a support agent to approve it. Track correct answers, citation
support, refusal when evidence is missing, and human edit rate.

??? question "The assistant cites last year's return policy. Should you fine-tune it?"
    Check which source version was indexed and retrieved. For changing factual material,
    update the corpus and retrieval filters, then evaluate citation grounding. Fine-tuning
    is more suitable when the problem is consistent model behavior or format.

## Practice the distinctions that change the answer

| When you see this | Ask this before choosing |
|---|---|
| Imbalanced classification | What is the relative cost of a false positive and a false negative? Select a metric and threshold that reflect it. |
| A model performs well in training but poorly on new data | Were preprocessing and model selection fitted only on training/validation data? Compare held-out performance and look for overfitting or leakage. |
| Users need answers based on frequently updated private facts | Can retrieval get the right permitted document? Measure retrieval separately from generation. |
| The model knows the facts but ignores the requested format | Test clearer instructions, examples, or structured output before trying fine-tuning. |
| Good aggregate quality hides poor results for one group | Evaluate the relevant subgroup, inspect representation and error types, and check the mitigation against held-out examples. |
| A source document contains sensitive text | Decide who can retrieve it, what can reach a model, and which logs and evaluation exports may retain it. |

**Worked metric choice.** On 1,000 alerts, the classifier raises 50 flags. Of those, 40 are
true positives. There are 20 positives it missed. Precision is 40/50 = **80%**. Recall is
40/60 ≈ **67%**. If missing a case is especially costly, examine ways to improve recall and
measure the additional false alarms. Accuracy alone can hide the trade-off.

For a generative application, measure task success on representative cases. Similarity to a
reference answer can miss fabricated details or unsafe suggestions. For RAG, test whether the
right document appears in the retrieved set, then whether the response is supported by that
document. Human review is valuable for ambiguous and high-impact outcomes.
[Foundation model application domain](https://docs.aws.amazon.com/aws-certification/latest/ai-practitioner-01/ai-practitioner-01-domain3.html)

## Exam-style cases

??? question "1. AI and ML — which metric fits missed urgent tickets?"
    The support team can review extra flags, but missing an urgent ticket is costly.
    Which metric best captures the fraction of urgent tickets detected?

    A. Precision. B. Recall. C. Mean squared error. D. Inference latency.

    **B.** Recall divides true positives by all actual positives. Precision divides by
    predicted positives. Mean squared error fits numeric prediction, and latency measures speed.

??? question "2. Generative AI — which AWS service fits the model requirement?"
    A team wants to compare supported foundation models using a managed API, with no custom
    model training or hosting in the first release.

    A. Amazon Bedrock. B. Amazon Textract. C. Amazon Transcribe. D. AWS Glue.

    **A.** Bedrock fits managed foundation model inference. Textract and Transcribe solve
    specific extraction tasks. Glue handles data integration.

??? question "3. Foundation models — improve policy accuracy"
    Support answers must reflect a policy corpus updated weekly and show sources. What should
    the team try first?

    A. Raise temperature. B. Fine-tune weekly. C. Retrieve approved current documents and ground the answer. D. Pretrain a model from scratch.

    **C.** Retrieval supplies current evidence and supports citations. Sampling changes do
    not update facts. Fine-tuning and pretraining require greater effort and do not by
    themselves provide source evidence per answer.

??? question "4. Responsible AI — decide whether to expand a pilot"
    Quality averages meet target, but the evaluation has very few examples from a key user
    group. What should the team do before expansion?

    A. Approve based on the aggregate. B. Drop the group's errors from the report.
    C. Collect representative evaluation cases and compare group error rates. D. Increase output length.

    **C.** The aggregate cannot establish performance for a poorly represented group.
    Collect meaningful evidence, review failure types, and reassess after mitigation.

??? question "5. Security — keep internal documents restricted"
    Two teams use one retrieval index with different entitlements. Which two controls help
    prevent exposure? Choose two.

    A. Enforce document entitlement in retrieval. B. Scope access to prompt and evaluation logs.
    C. Tell the model to remember the user's team. D. Increase context length.

    **A and B.** Restrict the actual data path and the stored artifacts. Model instructions
    and a larger context window cannot establish authorization.


??? question "6. Evaluation — retrieval and generation require different fixes"
    Version A retrieves the right document on 90 of 100 questions and answers 63 of those
    correctly. Version B retrieves it on 78 questions and answers 70 of those correctly.
    Which change is better, and what evidence should decide rollout?

    **The stages move in opposite directions.** A has better retrieval recall. B has better
    conditional answer quality and higher grounded success in this set, 70% versus 63%.
    Compare critical topics, denied and unanswerable questions, latency, and cost against
    release criteria before choosing. Inspect B's additional retrieval misses separately.

### Practice drill

For six business tasks, classify the problem, name the simplest viable technique or AWS
service, choose one success metric and one failure metric, and describe the first safeguard.
Repeat using unfamiliar tasks until you can justify why alternatives are weaker.

## Related

- [AI business strategy and adoption](ai-business-strategist.md)
- [Generative AI implementation](generative-ai-developer.md)
