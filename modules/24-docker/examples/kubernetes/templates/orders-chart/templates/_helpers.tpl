{{- define "orders-template-example.selectorLabels" -}}
app.kubernetes.io/name: orders
app.kubernetes.io/instance: {{ .Release.Name | quote }}
{{- end }}
