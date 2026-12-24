FROM debian:bookworm-slim

# Digest authentication only with mod_auth_digest
RUN apt-get update && \
    apt-get install -y --no-install-recommends apache2 && \
    rm -rf /var/lib/apt/lists/* && \
    a2enmod auth_digest dav dav_fs && \
    mkdir -p /data && chown -R www-data:www-data /data

COPY digest.conf /etc/apache2/sites-available/000-default.conf
COPY digest_users /etc/apache2/digest_users

EXPOSE 80
CMD ["apache2ctl", "-D", "FOREGROUND"]
