# Webhook relay: GitHub cannot reach a Jenkins running on localhost, so GitHub sends its
# webhooks to a smee.io channel and this client forwards them to Jenkins inside the
# Docker network. Payloads keep their signature, which Jenkins verifies with the
# webhook secret.
FROM node:24-alpine3.24

RUN npm install --global smee-client@5.0.0 && npm cache clean --force

USER node

CMD ["sh", "-c", "smee --url \"$SMEE_URL\" --target \"$SMEE_TARGET\""]
