# Publica la web de AdminTaxi (compilada a WebAssembly) con nginx.
# Antes de subir cambios, compila con:  powershell -ExecutionPolicy Bypass -File publicar-web.ps1
FROM nginx:alpine

COPY deploy/nginx/mime.types           /etc/nginx/admintaxi-mime.types
COPY deploy/nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY deploy/html/                      /usr/share/nginx/html/

# Puerto por defecto; Render lo cambia con la variable PORT
ENV PORT=80
EXPOSE 80
