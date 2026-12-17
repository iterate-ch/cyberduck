FROM debian:bookworm-slim

# NTLM authentication with mod_auth_gssapi and the gss-ntlmssp mechanism verifying passwords from a local file
RUN apt-get update && \
    apt-get install -y --no-install-recommends apache2 libapache2-mod-auth-gssapi gss-ntlmssp && \
    rm -rf /var/lib/apt/lists/* && \
    a2enmod auth_gssapi dav dav_fs && \
    mkdir -p /data/dropbox && chown -R www-data:www-data /data

COPY ntlm.conf /etc/apache2/sites-available/000-default.conf
COPY ntlm_users /etc/apache2/ntlm_users

# Users with password in format DOMAIN:USER:PASSWORD
ENV NTLM_USER_FILE=/etc/apache2/ntlm_users
# Accept NTLMv1 responses sent by HttpClient when the challenge contains no target name
ENV LM_COMPAT_LEVEL=0

EXPOSE 80
CMD ["apache2ctl", "-D", "FOREGROUND"]
