ENV ?= dev
k8s-up:
	sh deploy/scripts/k8s-up.sh $(ENV)
k8s-down:
	kubectl delete -k deploy/overlays/$(ENV)
k8s-render:
	kubectl kustomize deploy/overlays/$(ENV)
